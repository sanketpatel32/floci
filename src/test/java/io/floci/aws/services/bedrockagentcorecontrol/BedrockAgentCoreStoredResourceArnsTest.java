package io.floci.aws.services.bedrockagentcorecontrol;

import io.floci.aws.core.common.AwsException;
import io.floci.aws.core.common.RegionResolver;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** What Bedrock AgentCore gives IAM of a resource it keeps tags on: its tags, by its own ARN alone. */
class BedrockAgentCoreStoredResourceArnsTest {

    private static final String REGION = "us-east-1";
    private static final String ACCOUNT = "000000000000";
    private static final String PREFIX = "arn:aws:bedrock-agentcore:" + REGION + ":" + ACCOUNT + ":";

    private final BedrockAgentCoreControlService runtimeService = mock(BedrockAgentCoreControlService.class);
    private final BedrockAgentCoreGatewayService gatewayService = mock(BedrockAgentCoreGatewayService.class);
    private final BedrockAgentCoreMemoryService memoryService = mock(BedrockAgentCoreMemoryService.class);
    private final BedrockAgentCoreHarnessRegistry harnessRegistry = mock(BedrockAgentCoreHarnessRegistry.class);
    private final BedrockAgentCoreStoredResourceArns stored = new BedrockAgentCoreStoredResourceArns(
            new BedrockAgentCoreTagHandler(runtimeService, gatewayService, memoryService, harnessRegistry,
                    new RegionResolver(REGION, ACCOUNT)));

    /** Each kind of resource AgentCore tags answers its tags by the ARN its format writes, a tag without a value as "". */
    @Test
    void eachTaggedResourceAnswersItsTagsByItsOwnArn() {
        Map<String, String> unvalued = new HashMap<>();
        unvalued.put("team", null);
        when(runtimeService.getTagsByArn(REGION, PREFIX + "runtime/agent-AbCdEfGhIj")).thenReturn(unvalued);
        when(runtimeService.getEndpointTagsByArn(REGION, PREFIX + "runtime/agent-AbCdEfGhIj/runtime-endpoint/prod"))
                .thenReturn(Map.of("stage", "prod"));
        when(gatewayService.getTagsByArn(REGION, PREFIX + "gateway/gw-1")).thenReturn(Map.of("team", "gateway"));
        when(memoryService.getTagsByArn(REGION, PREFIX + "memory/mem-AbCdEfGhIj")).thenReturn(Map.of("team", "memory"));
        when(harnessRegistry.getTagsByArn(REGION, PREFIX + "harness/h-1")).thenReturn(Map.of("team", "harness"));

        assertEquals(Map.of("team", ""), stored.storedTags(PREFIX + "runtime/agent-AbCdEfGhIj"));
        assertEquals(Map.of("stage", "prod"),
                stored.storedTags(PREFIX + "runtime/agent-AbCdEfGhIj/runtime-endpoint/prod"));
        assertEquals(Map.of("team", "gateway"), stored.storedTags(PREFIX + "gateway/gw-1"));
        assertEquals(Map.of("team", "memory"), stored.storedTags(PREFIX + "memory/mem-AbCdEfGhIj"));
        assertEquals(Map.of("team", "harness"), stored.storedTags(PREFIX + "harness/h-1"));
    }

    /**
     * An ARN of another form, partition or service, one with a qualifier, or the older runtime forms the tag routes
     * also take, names no resource IAM reads tags of; none reaches the services.
     */
    @Test
    void anArnOfAnyOtherFormAnswersNoTags() {
        for (String arn : List.of(PREFIX + "agent/0f6a2c1e", PREFIX + "agentEndpoint/0f6a2c1e",
                PREFIX + "runtime/agent-AbCdEfGhIj:DEFAULT", PREFIX + "runtime/agent-AbCdEfGhIj/other/prod",
                PREFIX + "browser-custom/b-1", "arn:aws-cn:bedrock-agentcore:" + REGION + ":" + ACCOUNT + ":gateway/gw-1",
                "arn:aws:bedrock:" + REGION + ":" + ACCOUNT + ":gateway/gw-1", "gateway/gw-1", "arn:aws")) {
            assertEquals(Map.of(), stored.storedTags(arn), arn);
        }
        verifyNoInteractions(runtimeService, gatewayService, memoryService, harnessRegistry);
    }

    /** An ARN of another account or Region, or one naming nothing the caller has, answers no tags. */
    @Test
    void aResourceTheCallerDoesNotHaveAnswersNoTags() {
        when(gatewayService.getTagsByArn(REGION, PREFIX + "gateway/gone"))
                .thenThrow(new AwsException("ResourceNotFoundException", "Gateway not found: gone", 404));

        assertEquals(Map.of(), stored.storedTags(PREFIX + "gateway/gone"));
        assertEquals(Map.of(), stored.storedTags(PREFIX.replace(ACCOUNT, "111111111111") + "gateway/gw-1"));
        assertEquals(Map.of(), stored.storedTags(PREFIX.replace(REGION, "us-west-2") + "memory/mem-AbCdEfGhIj"));
    }
}
