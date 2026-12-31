package com.cloudSavvy.aws.kms;

import com.cloudSavvy.aws.common.ResourceAge;
import com.cloudSavvy.utils.TimeUtils;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.services.kms.KmsClient;
import software.amazon.awssdk.services.kms.model.GetKeyLastUsageResponse;
import software.amazon.awssdk.services.kms.model.KeyManagerType;
import software.amazon.awssdk.services.kms.model.KeyMetadata;
import software.amazon.awssdk.services.kms.model.KmsException;
import software.amazon.awssdk.services.kms.model.ListKeysRequest;

@Slf4j
@AllArgsConstructor
public class KmsAccessor {
    private final KmsClient client;

    public List<KeyMetadata> listCustomerKeys() {
        List<KeyMetadata> keys = new ArrayList<>();
        client.listKeysPaginator(ListKeysRequest.builder().build()).keys().forEach(entry -> {
            try {
                KeyMetadata key = client.describeKey(request -> request.keyId(entry.keyId())).keyMetadata();
                if (key.keyManager() == KeyManagerType.CUSTOMER) {
                    keys.add(key);
                }
            } catch (KmsException e) {
                // A key policy can deny access to a single key
                log.warn("Cannot describe key {}: {}", entry.keyId(), e.getMessage());
            }
        });
        return keys;
    }

    // Unused means no encrypt or decrypt for three months, with KMS tracking usage for at least that long
    public boolean isUnused(String keyId) {
        try {
            GetKeyLastUsageResponse response = client.getKeyLastUsage(request -> request.keyId(keyId));
            if (response.keyLastUsage() != null && response.keyLastUsage().timestamp() != null) {
                return TimeUtils.getElapsedTimeInDays(response.keyLastUsage().timestamp()) > ResourceAge.THREE_MONTHS;
            }
            return response.trackingStartDate() != null
                    && TimeUtils.getElapsedTimeInDays(response.trackingStartDate()) > ResourceAge.THREE_MONTHS;
        } catch (KmsException e) {
            log.warn("Cannot read last usage of key {}: {}", keyId, e.getMessage());
            return false;
        }
    }
}
