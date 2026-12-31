package com.cloudSavvy.aws.lambda;

import com.google.common.collect.ImmutableMap;
import java.time.LocalDate;
import java.time.ZoneOffset;
import com.cloudSavvy.aws.cloudwatch.CloudWatchAccessor;
import com.cloudSavvy.aws.rule.RuleResult;
import com.cloudSavvy.common.AnalyzerRule;
import com.cloudSavvy.common.IssueData;
import com.cloudSavvy.common.ServiceData;
import com.cloudSavvy.utils.CdkUtils;
import com.cloudSavvy.utils.TimeUtils;
import com.cloudSavvy.aws.common.AWSService;
import com.cloudSavvy.aws.common.EntityType;
import com.cloudSavvy.aws.common.IssueCode;
import com.cloudSavvy.aws.rule.RuleContext;
import com.cloudSavvy.common.ResourceMetadata;
import com.google.common.collect.ImmutableSet;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.services.cloudwatch.model.MetricDataResult;
import software.amazon.awssdk.services.lambda.model.Architecture;
import software.amazon.awssdk.services.lambda.model.FunctionConfiguration;
import software.amazon.awssdk.services.lambda.model.ProvisionedConcurrencyConfigListItem;
import software.amazon.awssdk.services.lambda.model.Runtime;
import software.amazon.awssdk.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@AllArgsConstructor
public class LambdaFunctionUsageRule implements AnalyzerRule {

    private LambdaAccessor lambdaAccessor;

    private CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.LAMBDA_FUNCTION;
    private static final String AWS_NODEJS_CONNECTION_REUSE_ENABLED = "AWS_NODEJS_CONNECTION_REUSE_ENABLED";

    private static final ImmutableSet<Runtime> ARM64_SUPPORTED_RUNTIMES = ImmutableSet.<Runtime>builder()
            .add(Runtime.NODEJS12_X).add(Runtime.NODEJS14_X).add(Runtime.NODEJS16_X)
            .add(Runtime.NODEJS18_X).add(Runtime.NODEJS20_X).add(Runtime.NODEJS22_X).add(Runtime.NODEJS24_X)
            .add(Runtime.RUBY2_7).add(Runtime.RUBY3_2).add(Runtime.RUBY3_3).add(Runtime.RUBY3_4)
            .add(Runtime.PYTHON3_8).add(Runtime.PYTHON3_9).add(Runtime.PYTHON3_10).add(Runtime.PYTHON3_11)
            .add(Runtime.PYTHON3_12).add(Runtime.PYTHON3_13).add(Runtime.PYTHON3_14).build();

    // These runtimes ship AWS SDK v2, which needs the variable to keep connections alive. Node.js 18 and later
    // ship SDK v3, which does that by default.
    private static final ImmutableSet<Runtime> NODEJS_SDK_V2_RUNTIMES = ImmutableSet.<Runtime>builder()
            .add(Runtime.NODEJS12_X).add(Runtime.NODEJS14_X).add(Runtime.NODEJS16_X).build();

    // https://docs.aws.amazon.com/lambda/latest/dg/lambda-runtimes.html
    // Names rather than the SDK's enum, which drops the oldest runtimes and lags behind the newest
    private static final ImmutableSet<String> DEPRECATED_RUNTIMES = ImmutableSet.of(
            "nodejs", "nodejs4.3", "nodejs4.3-edge", "nodejs6.10", "nodejs8.10", "nodejs10.x", "nodejs12.x",
            "nodejs14.x", "nodejs16.x", "nodejs18.x", "nodejs20.x",
            "python2.7", "python3.6", "python3.7", "python3.8", "python3.9", "python3.10",
            "ruby2.5", "ruby2.7", "ruby3.2",
            "dotnetcore1.0", "dotnetcore2.0", "dotnetcore2.1", "dotnetcore3.1", "dotnet5.0", "dotnet6", "dotnet8",
            "java8", "go1.x", "provided", "provided.al2");

    // Announced by AWS; each counts as deprecated from its date
    private static final ImmutableMap<String, LocalDate> DEPRECATION_DATES = ImmutableMap.<String, LocalDate>builder()
            .put("ruby3.3", LocalDate.of(2027, 3, 31))
            .put("nodejs22.x", LocalDate.of(2027, 5, 30))
            .put("python3.11", LocalDate.of(2027, 6, 30))
            .put("java8.al2", LocalDate.of(2027, 6, 30))
            .put("java11", LocalDate.of(2027, 6, 30))
            .put("java17", LocalDate.of(2027, 6, 30))
            .put("ruby3.4", LocalDate.of(2028, 3, 31))
            .put("nodejs24.x", LocalDate.of(2028, 4, 30))
            .put("python3.12", LocalDate.of(2028, 10, 31))
            .build();

    static boolean isDeprecated(String runtime, LocalDate today) {
        // Container image functions have no runtime
        if (runtime == null) {
            return false;
        }
        LocalDate date = DEPRECATION_DATES.get(runtime);
        return DEPRECATED_RUNTIMES.contains(runtime) || (date != null && !today.isBefore(date));
    }

    @Override
    public AWSService getAWSService() {
        return AWSService.Lambda;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();

        List<FunctionConfiguration> functions = lambdaAccessor.listFunctions();
        if (CollectionUtils.isNullOrEmpty(functions)) {
            return ruleResult;
        }

        functions = functions.stream()
                .filter(f -> !CdkUtils.isCdkInternalLambda(f.functionName()))
                .collect(Collectors.toList());

        List<String> provisionedFunctions = Collections.synchronizedList(new ArrayList<>());
        // One call per function, so not in parallel: Lambda throttles these quickly
        functions.forEach(functionConfig -> {
                    List<ProvisionedConcurrencyConfigListItem> provisionConfigs =
                            lambdaAccessor.listProvisionedConcurrencyConfigs(functionConfig.functionName());
                    if (!provisionConfigs.isEmpty()) {
                        provisionedFunctions.add(functionConfig.functionName());
                    }
                }
        );

        if (!provisionedFunctions.isEmpty()) {
            Map<String, MetricDataResult> functionsNameToDataResultMap =
                    cloudWatchAccessor.getLambdaInvocationsMetricData(provisionedFunctions);
            log.debug("functionsNameToDataResultMap: {}", functionsNameToDataResultMap);
            for (Map.Entry<String, MetricDataResult> entry : functionsNameToDataResultMap.entrySet()) {
                if (entry.getValue().values().isEmpty()) {
                    ruleResult.addIssueData(new IssueData(entityType,
                            entry.getKey(), IssueCode.LAMBDA_FUNCTION_PROVISIONED_BUT_NOT_USED));
                }
            }
        }

        // https://docs.aws.amazon.com/lambda/latest/dg/foundation-arch.html
        for (FunctionConfiguration function : functions) {
            if (ARM64_SUPPORTED_RUNTIMES.contains(function.runtime())) {
                Optional<Architecture> arm64Arch =
                        function.architectures().stream().filter(arch -> arch == Architecture.ARM64).findAny();
                if (arm64Arch.isEmpty()) {
                    ruleResult.addIssueData(new IssueData(entityType,
                            function.functionName(), IssueCode.LAMBDA_FUNCTION_ARCH_CAN_BE_ARM64));
                } else if (NODEJS_SDK_V2_RUNTIMES.contains(function.runtime())) {
                    Map<String, String> envVariables = function.environment() != null
                            ? function.environment().variables() : new HashMap<>();
                    if (!envVariables.containsKey(AWS_NODEJS_CONNECTION_REUSE_ENABLED)
                            || !"1".equals(envVariables.get(AWS_NODEJS_CONNECTION_REUSE_ENABLED))) {
                        ruleResult.addIssueData(new IssueData(entityType,
                                function.functionName(), IssueCode.AWS_NODEJS_CONNECTION_REUSE_ENABLED_MISSING));
                    }
                }
            }

            if (isDeprecated(function.runtimeAsString(), LocalDate.now(ZoneOffset.UTC))) {
                ruleResult.addIssueData(new IssueData(entityType,
                        function.functionName(), IssueCode.LAMBDA_RUNTIME_DEPRECATED));
            }
        }

        ruleResult.addServiceData(new ServiceData(entityType, functions.stream()
                .map(func -> new ResourceMetadata(func.functionName(),
                        TimeUtils.convertToInstant(func.lastModified()))).collect(Collectors.toList())));

        return ruleResult;
    }
}
