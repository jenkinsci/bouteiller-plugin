package io.jenkins.plugins.bouteiller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.model.User;
import hudson.security.ACL;
import hudson.util.FormValidation;
import io.jenkins.plugins.bouteiller.util.Json;
import java.util.List;
import java.util.Map;
import jenkins.model.Jenkins;
import jenkins.model.experimentalflags.NewManageJenkinsUserExperimentalFlag;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.HtmlElement;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockAuthorizationStrategy;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;
import org.springframework.security.access.AccessDeniedException;

@WithJenkins
class AdministrationTest {
    /** An identifier that must be encoded in a URL. */
    private static final String USER = "alice&bob+c d";

    /** Clicks the revocation of the only device, then confirms it in the dialog. */
    private static void revoke(JenkinsRule.WebClient client, HtmlPage page) throws Exception {
        HtmlElement link = page.querySelector(".jenkins-table a.confirmation-link");
        assertTrue(link.getAttribute("data-message").contains(USER), "the confirmation names the user");
        link.click();
        client.waitForBackgroundJavaScript(5_000);
        assertNotNull(RegistrationStore.get().find(USER, "device"), "nothing is revoked before the confirmation");
        HtmlElement ok = page.querySelector("dialog [data-id=ok]");
        assertNotNull(ok, "the revocation asks for a confirmation");
        ok.click();
        client.waitForBackgroundJavaScript(5_000);
    }

    @Test
    void globalConfigurationRoundTrips(JenkinsRule j) throws Exception {
        BouteillerConfiguration configuration = BouteillerConfiguration.get();
        configuration.setRelayUrl("https://relay.example.com/");
        configuration.setUseProxy(false);
        configuration.setPushEnabled(false);
        j.configRoundtrip();
        assertEquals("https://relay.example.com", configuration.getRelayUrl());
        assertFalse(configuration.isUseProxy());
        assertFalse(configuration.isPushEnabled());
        configuration.setRelayUrl("  ");
        assertEquals(BouteillerConfiguration.DEFAULT_RELAY_URL, configuration.getRelayUrl());
    }

    @Test
    void saysThatNoDeviceIsRegistered(JenkinsRule j) throws Exception {
        HtmlPage page = j.createWebClient().goTo("manage/bouteiller-registrations/");
        HtmlElement notice = page.querySelector(".jenkins-notice");
        assertNotNull(notice, "the empty state is a notice of the design library");
        assertEquals("No device is registered.", notice.asNormalizedText());
        assertNotNull(notice.querySelector("svg"), "the symbol of the notice exists");
        assertNull(page.querySelector(".jenkins-table"));
        assertEquals(1, page.querySelectorAll("h1").size(), "the title of the page is shown once");
    }

    @Test
    void listsAndRevokesRegistrations(JenkinsRule j) throws Exception {
        RegistrationStore.get().update(USER, "device", previous -> Registration.fromJson("device", USER,
                Json.parseObject(TestSupport.registrationBody("ab".repeat(32), null)), previous, 0));
        JenkinsRule.WebClient client = j.createWebClient();
        HtmlPage page = client.goTo("manage/bouteiller-registrations/");
        String text = page.asNormalizedText();
        assertTrue(text.contains(USER), text);
        assertTrue(text.contains("…" + "ab".repeat(4)), text);
        assertFalse(page.asXml().contains("ab".repeat(32)), "the page never shows the whole device token");

        revoke(client, page);
        assertNull(RegistrationStore.get().find(USER, "device"));
    }

    /** The experimental layout of <em>Manage Jenkins</em> loads the content of the page after the page itself. */
    @Test
    void listsAndRevokesRegistrationsInTheExperimentalLayout(JenkinsRule j) throws Exception {
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User admin = User.getById("admin", true);
        admin.addProperty(new UserExperimentalFlagsProperty(
                Map.of(new NewManageJenkinsUserExperimentalFlag().getFlagKey(), "true")));
        RegistrationStore.get().update(USER, "device", previous -> Registration.fromJson("device", USER,
                Json.parseObject(TestSupport.registrationBody("ab".repeat(32), null)), previous, 0));
        JenkinsRule.WebClient client = j.createWebClient().login("admin");
        HtmlPage page = client.goTo("manage/bouteiller-registrations/");
        client.waitForBackgroundJavaScript(10_000);
        assertNotNull(page.querySelector(".app-settings-container"), "the experimental layout is used");
        assertTrue(page.asNormalizedText().contains(USER), page.asNormalizedText());
        assertEquals(1, page.querySelectorAll(".app-settings-container h1").size(), "the title is shown once");

        revoke(client, page);
        assertNull(RegistrationStore.get().find(USER, "device"));
    }

    @Test
    void marksTheAdvancedSettingsAsEditedOnlyWhenTheyAre(JenkinsRule j) throws Exception {
        assertFalse(isMarkedAsEdited(j), "default settings");
        BouteillerConfiguration.get().setRelayUrl("https://relay.example.com");
        assertTrue(isMarkedAsEdited(j), "another relay");
    }

    /** Whether the <em>Advanced</em> section that holds the relay URL shows the mark of customized settings. */
    private static boolean isMarkedAsEdited(JenkinsRule j) throws Exception {
        HtmlPage page = j.createWebClient().goTo("configure");
        HtmlElement field = page.querySelector("input[name='_.relayUrl']");
        HtmlElement section = (HtmlElement) field.getFirstByXPath(
                "ancestor::*[contains(concat(' ', @class, ' '), ' jenkins-section ')][1]");
        // The label itself is always in the page, hidden: Jenkins shows it when this element exists.
        return section.querySelector(".advanced-customized-fields-info") != null;
    }

    @Test
    void checksTheRelayUrlForAdministratorsOnly(JenkinsRule j) {
        BouteillerConfiguration configuration = BouteillerConfiguration.get();
        assertEquals(FormValidation.Kind.OK, configuration.doCheckRelayUrl("https://relay.example.com").kind);
        assertEquals(FormValidation.Kind.WARNING, configuration.doCheckRelayUrl("http://relay.example.com").kind);
        assertEquals(FormValidation.Kind.ERROR, configuration.doCheckRelayUrl("relay").kind);

        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        j.jenkins.setAuthorizationStrategy(
                new MockAuthorizationStrategy().grant(Jenkins.READ).everywhere().toEveryone());
        try (var ignored = ACL.as2(Jenkins.ANONYMOUS2)) {
            assertThrows(AccessDeniedException.class, () -> configuration.doCheckRelayUrl("https://relay.example.com"));
        }
    }

    @Test
    void everySettingHasAHelp(JenkinsRule j) throws Exception {
        String descriptor = BouteillerConfiguration.get().getDescriptorUrl();
        for (String field : List.of("pushEnabled", "sonarEnabled", "dependencyTrackEnabled", "relayUrl", "useProxy")) {
            String help = j.createWebClient()
                    .goTo(descriptor + "/help/" + field, "text/html")
                    .getWebResponse()
                    .getContentAsString();
            assertTrue(help.contains("<div>"), field + ": " + help);
        }
    }
}
