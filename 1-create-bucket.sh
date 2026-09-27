#!/bin/bash
set -eo pipefail

ENV_NAME=${1:-}
if [ -z "$ENV_NAME" ]; then
    read -p "Environment name (e.g. dev, prod, staging): " ENV_NAME
fi

ENV_FILE=".env.$ENV_NAME"

BUCKET_NAME=""
AWS_PROFILE="default"
AWS_REGION="us-east-1"
LIFECYCLE_DAYS="60"

if [ -f "$ENV_FILE" ]; then
    # Env file already configured — reuse its values, no prompts
    source "$ENV_FILE"
    echo "Using existing config from $ENV_FILE"
    echo "  Profile:        $AWS_PROFILE"
    echo "  Region:         $AWS_REGION"
    echo "  Lifecycle days: $LIFECYCLE_DAYS"
else
    read -p "AWS Profile Name [${AWS_PROFILE}]: " input
    AWS_PROFILE=${input:-$AWS_PROFILE}

    read -p "AWS Region [${AWS_REGION}]: " input
    AWS_REGION=${input:-$AWS_REGION}

    read -p "Delete objects older than N days [${LIFECYCLE_DAYS}]: " input
    LIFECYCLE_DAYS=${input:-$LIFECYCLE_DAYS}
fi

BUCKET_NAME_FILE="bucket-name.txt"

if [ -f "$BUCKET_NAME_FILE" ]; then
    BUCKET_NAME=$(cat "$BUCKET_NAME_FILE" | tr -d ' \t\n')
    echo "Using existing bucket from $BUCKET_NAME_FILE: $BUCKET_NAME"
else
    BUCKET_ID=$(dd if=/dev/random bs=8 count=1 2>/dev/null | od -An -tx1 | tr -d ' \t\n')
    BUCKET_NAME=lambda-artifacts-$BUCKET_ID
    aws s3 mb s3://$BUCKET_NAME --profile=$AWS_PROFILE --region=$AWS_REGION
    echo "$BUCKET_NAME" > "$BUCKET_NAME_FILE"
fi

# Apply lifecycle rule to auto-delete objects older than LIFECYCLE_DAYS
LIFECYCLE_JSON=$(cat <<EOF
{
    "Rules": [
        {
            "ID": "expire-after-${LIFECYCLE_DAYS}-days",
            "Filter": {},
            "Status": "Enabled",
            "Expiration": {
                "Days": ${LIFECYCLE_DAYS}
            }
        }
    ]
}
EOF
)

aws s3api put-bucket-lifecycle-configuration \
    --bucket "$BUCKET_NAME" \
    --lifecycle-configuration "$LIFECYCLE_JSON" \
    --profile "$AWS_PROFILE" \
    --region "$AWS_REGION"

echo "Lifecycle rule applied: objects older than $LIFECYCLE_DAYS days will be deleted automatically."

# Write or update the env file
if [ -f "$ENV_FILE" ]; then
    # Preserve values this script doesn't manage
    EXISTING_EMAIL=$(grep "^EMAIL_ADDRESS=" "$ENV_FILE" | cut -d= -f2-)
    EXISTING_SNS=$(grep "^CREATE_SNS_TOPIC=" "$ENV_FILE" | cut -d= -f2-)
    EXISTING_SNS=${EXISTING_SNS:-false}

    cat > "$ENV_FILE" <<EOF
BUCKET_NAME=$BUCKET_NAME
AWS_PROFILE=$AWS_PROFILE
AWS_REGION=$AWS_REGION
LIFECYCLE_DAYS=$LIFECYCLE_DAYS
EMAIL_ADDRESS=$EXISTING_EMAIL
CREATE_SNS_TOPIC=$EXISTING_SNS
EOF
else
    cat > "$ENV_FILE" <<EOF
BUCKET_NAME=$BUCKET_NAME
AWS_PROFILE=$AWS_PROFILE
AWS_REGION=$AWS_REGION
LIFECYCLE_DAYS=$LIFECYCLE_DAYS
EMAIL_ADDRESS=
CREATE_SNS_TOPIC=false
EOF
    echo "Created $ENV_FILE — set EMAIL_ADDRESS before deploying."
fi

echo "Bucket $BUCKET_NAME saved to $ENV_FILE"