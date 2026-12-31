#!/bin/bash
# Builds CloudSavvy and deploys it with the settings of .env.<name>.
set -eo pipefail

ENV_NAME=${1:-}
if [ -z "$ENV_NAME" ] && [ -t 0 ]; then
    read -p "Environment name (e.g. dev, prod, staging): " ENV_NAME
fi
if [ -z "$ENV_NAME" ]; then
    echo "Usage: bash 2-deploy.sh <environment name>" >&2
    exit 1
fi

ENV_FILE=".env.$ENV_NAME"

if [ ! -f "$ENV_FILE" ]; then
    echo "Error: $ENV_FILE not found. Run 1-create-bucket.sh $ENV_NAME first."
    exit 1
fi

source "$ENV_FILE"

if [ -z "$BUCKET_NAME" ] || [ -z "$EMAIL_ADDRESS" ]; then
    echo "Error: BUCKET_NAME and EMAIL_ADDRESS must be set in $ENV_FILE"
    exit 1
fi

# An empty profile means the credentials of the environment; the AWS CLI rejects an empty AWS_PROFILE
if [ -n "$AWS_PROFILE" ]; then export AWS_PROFILE; else unset AWS_PROFILE; fi
AWS_REGION=${AWS_REGION:-us-east-1}
CREATE_SNS_TOPIC=${CREATE_SNS_TOPIC:-false}
TEMPLATE=template.yml

echo "Deploying to environment: $ENV_NAME"
echo "  Bucket:    $BUCKET_NAME"
echo "  Profile:   ${AWS_PROFILE:-(default credentials)}"
echo "  Region:    $AWS_REGION"
echo "  Email:     $EMAIL_ADDRESS"
echo "  SNS Topic: $CREATE_SNS_TOPIC"

./gradlew buildZip
aws cloudformation package --template-file $TEMPLATE --s3-bucket $BUCKET_NAME --output-template-file out.yml --region=$AWS_REGION
aws cloudformation deploy --template-file out.yml --stack-name cloudsavvy \
    --parameter-overrides EmailAddress=$EMAIL_ADDRESS LambdaBucket=$BUCKET_NAME CreateSnsTopic=$CREATE_SNS_TOPIC \
    --capabilities CAPABILITY_NAMED_IAM --region=$AWS_REGION

echo
echo "Deployed. Two more steps:"
echo "  1. Open the verification email AWS sent to $EMAIL_ADDRESS and click the link (first deployment only)."
echo "  2. To run it now instead of at 23:00 UTC:"
echo "     aws lambda invoke --function-name CloudSavvyExecutorFunction --invocation-type Event \\"
echo "       --region $AWS_REGION${AWS_PROFILE:+ --profile $AWS_PROFILE} /dev/stdout"
