#!/bin/bash
# Creates the S3 bucket that holds the deployment package of one environment, and writes .env.<name>.
# Asks questions only in a terminal. Otherwise, or to skip them, pass the values as environment variables:
#   EMAIL_ADDRESS=you@example.com AWS_REGION=us-east-1 bash 1-create-bucket.sh dev
set -eo pipefail

ENV_NAME=${1:-}
if [ -z "$ENV_NAME" ] && [ -t 0 ]; then
    read -p "Environment name (e.g. dev, prod, staging): " ENV_NAME
fi
if [ -z "$ENV_NAME" ]; then
    echo "Usage: bash 1-create-bucket.sh <environment name>" >&2
    exit 1
fi

ENV_FILE=".env.$ENV_NAME"
BUCKET_NAME=""

if [ -f "$ENV_FILE" ]; then
    # Env file already configured: reuse its values, no prompts
    source "$ENV_FILE"
    echo "Using existing config from $ENV_FILE"
else
    if [ -t 0 ]; then
        read -p "AWS profile name (empty for the default credentials) [${AWS_PROFILE:-}]: " input
        AWS_PROFILE=${input:-$AWS_PROFILE}
        read -p "AWS region [${AWS_REGION:-us-east-1}]: " input
        AWS_REGION=${input:-$AWS_REGION}
        read -p "Email address for the reports [${EMAIL_ADDRESS:-}]: " input
        EMAIL_ADDRESS=${input:-$EMAIL_ADDRESS}
        read -p "Delete deployment packages older than N days [${LIFECYCLE_DAYS:-60}]: " input
        LIFECYCLE_DAYS=${input:-$LIFECYCLE_DAYS}
    fi
fi

AWS_REGION=${AWS_REGION:-us-east-1}
LIFECYCLE_DAYS=${LIFECYCLE_DAYS:-60}
CREATE_SNS_TOPIC=${CREATE_SNS_TOPIC:-false}
# An empty profile means the credentials of the environment; the AWS CLI rejects an empty AWS_PROFILE
if [ -n "$AWS_PROFILE" ]; then export AWS_PROFILE; else unset AWS_PROFILE; fi

# Every environment has its own bucket: a bucket belongs to one account and one region
if [ -z "$BUCKET_NAME" ]; then
    BUCKET_ID=$(dd if=/dev/urandom bs=8 count=1 2>/dev/null | od -An -tx1 | tr -d ' \t\n')
    BUCKET_NAME=lambda-artifacts-$BUCKET_ID
fi
if ! aws s3api head-bucket --bucket "$BUCKET_NAME" --region "$AWS_REGION" >/dev/null 2>&1; then
    aws s3 mb "s3://$BUCKET_NAME" --region "$AWS_REGION"
fi

aws s3api put-bucket-lifecycle-configuration \
    --bucket "$BUCKET_NAME" \
    --region "$AWS_REGION" \
    --lifecycle-configuration "{\"Rules\":[{\"ID\":\"expire-after-${LIFECYCLE_DAYS}-days\",\"Filter\":{},\"Status\":\"Enabled\",\"Expiration\":{\"Days\":${LIFECYCLE_DAYS}}}]}"
echo "Deployment packages older than $LIFECYCLE_DAYS days are deleted automatically."

cat > "$ENV_FILE" <<ENV
BUCKET_NAME=$BUCKET_NAME
AWS_PROFILE=${AWS_PROFILE:-}
AWS_REGION=$AWS_REGION
LIFECYCLE_DAYS=$LIFECYCLE_DAYS
EMAIL_ADDRESS=${EMAIL_ADDRESS:-}
CREATE_SNS_TOPIC=$CREATE_SNS_TOPIC
ENV

echo "Saved $ENV_FILE"
if [ -z "${EMAIL_ADDRESS:-}" ]; then
    echo "Set EMAIL_ADDRESS in $ENV_FILE before deploying."
fi
