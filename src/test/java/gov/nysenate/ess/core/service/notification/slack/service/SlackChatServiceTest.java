package gov.nysenate.ess.core.service.notification.slack.service;

import com.google.common.collect.ImmutableList;
import gov.nysenate.ess.core.BaseTest;
import gov.nysenate.ess.core.annotation.SillyTest;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.springframework.beans.factory.annotation.Autowired;

@Category(SillyTest.class)
public class SlackChatServiceTest extends BaseTest {

    @Autowired
    SlackChatService slackChatService;

    private static final String testMessageText = "This is a test message from ";

    private static final ImmutableList<String> slackers =
            ImmutableList.of("readman");

    @Ignore
    @Test
    public void sendMessageTest() {
        slackChatService.sendMessage(testMessageText);
    }

}

