<!-- TOC -->
  * [CLOUDSAVVY](#cloudsavvy)
  * [Running From Local Computer](#running-from-local-computer)
    * [Running From Command line From Local Computer](#running-from-command-line-from-local-computer)
    * [Running From Command line With Specific Region](#running-from-command-line-with-specific-region)
    * [Running From Command line With AWS Profile](#running-from-command-line-with-aws-profile)
  * [Deploying to AWS](#deploying-to-aws)
    * [Before you start](#before-you-start)
    * [What gets installed](#what-gets-installed)
    * [Deploy](#deploy)
    * [After the first deployment](#after-the-first-deployment)
    * [Several environments](#several-environments)
    * [What it costs](#what-it-costs)
    * [Remove it](#remove-it)
    * [Problems](#problems)
  * [Sample Report](#sample-report)
  * [Development](#development)
    * [Setting Up Development Environment](#setting-up-development-environment)
    * [Debugging Arguments For Development](#debugging-arguments-for-development)
    * [Testing](#testing)
<!-- TOC -->

## CLOUDSAVVY
CloudSavvy monitors and detects anomalies in your AWS account, 
aiding in cost reduction and performance enhancement. 
It can be executed from your local computer or deployed to any region 
within your AWS account. CloudSavvy runs daily if deployed to AWS account, delivering results via 
email and storing them in an S3 bucket named `cloudsavvy-"AccountId"-"Region"`. 
The `template.yml` file is utilized to configure the necessary 
resources for running CloudSavvy.

## Running From Local Computer
### Running From Command line From Local Computer
./gradlew run   
Build system uses Gradle.   
If no region is provided,
application detects all regions enabled in the AWS environment. Results are 
created at Results folder. IntelliJ IDEA Community Edition is used for development.

### Running From Command line With Specific Region
./gradlew run --args='-r us-east-1'

### Running From Command line With AWS Profile
AWS_PROFILE=`Profile Name` ./gradlew run

## Deploying to AWS

AI agents: follow [AGENTS.md](AGENTS.md), which has the same steps without questions.

### Before you start
- An AWS account, and credentials allowed to create CloudFormation stacks, IAM roles, Lambda functions,
  S3 buckets, EventBridge rules and SES identities (an administrator is simplest)
- [AWS CLI](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html) version 2, [set up](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-quickstart.html)
- JDK 21 or newer (`java -version`)
- An email address whose inbox you can open

### What gets installed
A CloudFormation stack named `cloudsavvy`: a Lambda function that runs every day at 23:00 UTC, an S3 bucket
for its reports (kept 60 days), an SES email identity for your address and, optionally, an SNS topic.

**Access:** the function's role has AWS's `ReadOnlyAccess` policy. That reaches the data in your account,
not only its settings. It can write only to its own report bucket, send email, and publish to its topic.

One deployment per account is enough: it scans every region.

### Deploy
```bash
bash 1-create-bucket.sh prod     # asks for profile, region and email, and writes .env.prod
bash 2-deploy.sh prod
```

### After the first deployment
1. **Verify your email address.** AWS sends a message with a link. No report arrives until you click it.
2. Run it once, rather than waiting until 23:00 UTC:
   ```bash
   aws lambda invoke --function-name CloudSavvyExecutorFunction --invocation-type Event --region us-east-1 /dev/stdout
   ```
   Use the region and profile you deployed with. A run takes several minutes; the report arrives by email
   (check the spam folder) and is stored in the `cloudsavvy-<account id>-<region>` bucket.
3. Optional: for the cost spike check, turn on
   [billing alerts](https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/monitor_estimated_charges_with_cloudwatch.html)
   in your billing preferences.

### Several environments
Each environment (account or region) has its own `.env.<name>` file and its own deployment bucket.
The files are gitignored. See [.env.example](.env.example).

```bash
bash 2-deploy.sh dev
bash 2-deploy.sh prod
```

### What it costs
CloudSavvy is free. AWS bills what it uses: mainly CloudWatch metric requests, and small amounts for S3,
logs, tracing and email. The Lambda time of one daily run normally fits in the free tier. We have not
measured the total precisely; it grows with the number of resources in the account.

### Remove it
```bash
aws s3 rm s3://cloudsavvy-<account id>-<region> --recursive
aws cloudformation delete-stack --stack-name cloudsavvy --region <region>
aws s3 rb s3://<BUCKET_NAME from .env file> --force
```

### Problems
| Symptom | Cause |
|---|---|
| No email | The address is not verified yet, or the message is in spam |
| Stack fails on `NotificationEmail` | The address is already an SES identity in that region; use another address or region, or remove that identity if nothing else uses it |
| Stack fails on an existing function or bucket | CloudSavvy is already deployed in this account |
| `Email sent` is missing from the logs | See the errors in the log group `/aws/lambda/CloudSavvyExecutorFunction` |

## Sample Report

![alt text](https://raw.githubusercontent.com/CanMageOfficial/CloudSavvy/main/Samples/Sample_Report_1.png)

## Development

### Setting Up Development Environment
1. Install IntelliJ IDEA from https://www.jetbrains.com/idea/
2. Enable annotation processing https://www.baeldung.com/lombok-ide
3. Build project

### Debugging Arguments For Development
1. Running with a region:
   1. run --args="-r us-east-1"
2. Running with regions:
   1. run --args="-r us-east-1,us-east-2"
3. Environment variables to emulate lambda environment: 
   1. AWS_REGION=us-east-2;LAMBDA_TASK_ROOT=1;IGNORE_RESOURCE_AGE=true;RUNNING_AWS_ACCOUNT_ID=12345;
TO_EMAIL_ADDRESSES=`Email addresses to send results`,;IGNORE_AVAILABILITY=false;REGIONS=us-east-1,us-east-2,us-west-1;
RESULTS_BUCKET=`bucket to upload results`;
NOTIFICATION_TOPIC_ARN=`SNS topic arn to create notification when run completes`;
FROM_EMAIL_ADDRESS=`your email address to send email from`;IS_DEBUG=true

### Testing
1. Testing Redis:
   https://docs.aws.amazon.com/AmazonElastiCache/latest/red-ug/GettingStarted.ConnectToCacheNode.html

