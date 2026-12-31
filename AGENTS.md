# Deploying CloudSavvy (instructions for AI agents)

Run everything from the repository root. No step below asks a question.

## Ask your user first
- The email address for the reports, and whether they can open its inbox now.
- Which AWS account (profile) and region to deploy to. Default region: `us-east-1`.
- Their approval: the deployment creates resources that AWS may bill, and gives the Lambda function the
  `ReadOnlyAccess` policy, which can read data in the account, not only settings.

## Check
```bash
java -version                       # 21 or newer
aws --version                       # aws-cli/2
aws sts get-caller-identity         # add --profile <name> if needed; confirm the account with the user
aws cloudformation describe-stacks --stack-name cloudsavvy --region <region>
```
The last command should fail with "does not exist". If the stack exists, CloudSavvy is already deployed:
ask before updating it.

## Deploy
```bash
EMAIL_ADDRESS=<address> AWS_PROFILE=<profile> AWS_REGION=<region> bash 1-create-bucket.sh <name>
bash 2-deploy.sh <name>
```
Leave `AWS_PROFILE` out to use the credentials of your environment. `<name>` is any short label, such as
`prod`. The first command writes `.env.<name>`; do not commit it.

## Verify
1. **Stop and tell your user** to click the link in the verification email from AWS. You cannot do this for
   them. Check it:
   ```bash
   aws sesv2 get-email-identity --email-identity <address> --region <region> --query VerifiedForSendingStatus
   ```
   Continue when it prints `true`.
2. Start a run:
   ```bash
   aws lambda invoke --function-name CloudSavvyExecutorFunction --invocation-type Event --region <region> /dev/stdout
   ```
   `StatusCode` 202 only means it started.
3. After several minutes (the limit is 15), look for the proof:
   ```bash
   aws logs filter-log-events --log-group-name /aws/lambda/CloudSavvyExecutorFunction --region <region> \
     --filter-pattern '?"Email sent" ?ERROR ?"Task timed out"' --query 'events[].message' --output text
   ```
   Success is a line with `Email sent` and no `ERROR`. Report anything else to your user as it is.

Then ask your user to confirm the email arrived (it may be in spam).

## Remove
Only when your user asks: see "Remove it" in [README.md](README.md). It deletes the stored reports.

## Working on the code
```bash
./gradlew test
./gradlew run --args='-r us-east-1'   # scans with your credentials; results go to Results/
```
A check is a class implementing `AnalyzerRule`, registered in `dagger/AWSAnalyzerModule.java`, with an entry in
`IssueCode` and in the three `IssueCode*.properties` files.
