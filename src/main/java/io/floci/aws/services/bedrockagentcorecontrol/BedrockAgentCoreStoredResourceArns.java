package io.floci.aws.services.bedrockagentcorecontrol;

import io.floci.aws.core.common.AwsArnUtils;
import io.floci.aws.core.common.AwsException;
import io.floci.aws.core.common.StoredResourceArns;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What IAM asks Bedrock AgentCore of the resources a request names: the tags it keeps on a runtime, a runtime
 * endpoint, a gateway, a memory or a harness, read by the resource's own ARN, which the request-resources table's
 * resource-tag keys for the type take as their values ({@code aws:ResourceTag/<key>}). The table asks for a consent
 * portal, a code interpreter by its name or a configuration bundle to be found, which Floci does not serve, so there is
 * nothing to find. It also asks for the memory an event is in, through the event's id, which the path of
 * {@code GetEvent} and {@code DeleteEvent} already names, their handler reading the event in that memory alone, so
 * there is nothing more to give.
 */
@ApplicationScoped
public class BedrockAgentCoreStoredResourceArns implements StoredResourceArns {

    /**
     * A resource AgentCore keeps tags on, as its ARN format writes it: no qualifier, and none of the older runtime
     * forms ({@code agent/}, {@code agentEndpoint/}) the tag routes also take.
     */
    private static final Pattern TAGGED =
            Pattern.compile("runtime/[^/:]+(/runtime-endpoint/[^/:]+)?|(gateway|memory|harness)/[^/:]+");

    private final BedrockAgentCoreTagHandler tags;

    @Inject
    public BedrockAgentCoreStoredResourceArns(BedrockAgentCoreTagHandler tags) {
        this.tags = tags;
    }

    @Override
    public String namespace() {
        return "bedrock-agentcore";
    }

    @Override
    public Optional<String> find(String type, List<String> names, String region) {
        return Optional.empty();
    }

    @Override
    public Map<String, String> storedTags(String arn) {
        if (!AwsArnUtils.looksLikeArn(arn)) {
            return Map.of();
        }
        AwsArnUtils.Arn parsed;
        try {
            parsed = AwsArnUtils.parse(arn);
        } catch (IllegalArgumentException expected) {
            // An ARN AgentCore could not have written names none of its resources, so it has no tags to read.
            return Map.of();
        }
        if (!"bedrock-agentcore".equals(parsed.service()) || !TAGGED.matcher(parsed.resource()).matches()) {
            return Map.of();
        }
        try {
            return StoredResourceArns.withEmptyValues(tags.listTags(parsed.region(), arn));
        } catch (AwsException expected) {
            // No resource of the caller's in the ARN's partition, account and Region: there are no tags to read.
            return Map.of();
        }
    }
}
