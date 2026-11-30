
package com.group19.calorietrack.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.group19.calorietrack.user.AppUser;
import com.group19.calorietrack.user.UserRepository;
import com.group19.calorietrack.user.UserRole;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NavigationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setup() {
        createAccount("navuser@example.com", UserRole.USER);
        createAccount("navtrainer@example.com", UserRole.TRAINER);
        createAccount("navadmin@example.com", UserRole.ADMIN);
    }

    // Dashboard redirects
    @Test
    void userHomeRedirectsToDashboard() throws Exception {
        mockMvc.perform(get("/home")
                .with(user("navuser@example.com").roles("USER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void trainerHomeRedirectsToTrainerDashboard() throws Exception {
        mockMvc.perform(get("/home")
                .with(user("navtrainer@example.com").roles("TRAINER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/trainer/dashboard"));
    }

    @Test
    void adminHomeRedirectsToAdminDashboard() throws Exception {
        mockMvc.perform(get("/home")
                .with(user("navadmin@example.com").roles("ADMIN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"));
    }

    // Account settings navigation
    @Test
    void userSettingsShowsUserNavigation() throws Exception {
        mockMvc.perform(get("/account/settings")
                .with(user("navuser@example.com").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("navigationRole", "USER"))
                .andExpect(content().string(containsString("href=\"/meals\"")))
                .andExpect(content().string(containsString("href=\"/foodsearch\"")))
                .andExpect(content().string(containsString("href=\"/inbox\"")));
    }

    @Test
    void trainerSettingsShowsTrainerNavigation() throws Exception {
        mockMvc.perform(get("/account/settings")
                .with(user("navtrainer@example.com").roles("TRAINER")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("navigationRole", "TRAINER"))
                .andExpect(content().string(containsString("href=\"/inbox\"")))
                .andExpect(content().string(not(containsString("href=\"/meals\""))))
                .andExpect(content().string(not(containsString("href=\"/foodsearch\""))));
    }

    @Test
    void adminSettingsShowsAdminNavigation() throws Exception {
        mockMvc.perform(get("/account/settings")
                .with(user("navadmin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("navigationRole", "ADMIN"))
                .andExpect(content().string(not(containsString("href=\"/inbox\""))))
                .andExpect(content().string(not(containsString("href=\"/meals\""))))
                .andExpect(content().string(not(containsString("href=\"/foodsearch\""))));
    }

    // Inbox navigation
    @Test
    void userInboxKeepsNavigationLinks() throws Exception {
        mockMvc.perform(get("/inbox")
                .with(user("navuser@example.com").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/home\"")))
                .andExpect(content().string(containsString("href=\"/meals\"")))
                .andExpect(content().string(containsString("href=\"/account/settings\"")))
                .andExpect(content().string(containsString("aria-current=\"page\"")));
    }

    @Test
    void trainerInboxKeepsNavigationLinks() throws Exception {
        mockMvc.perform(get("/inbox")
                .with(user("navtrainer@example.com").roles("TRAINER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/home\"")))
                .andExpect(content().string(containsString("href=\"/account/settings\"")))
                .andExpect(content().string(not(containsString("href=\"/meals\""))));
    }

    // Access restrictions
    @Test
    void adminCannotAccessInbox() throws Exception {
        mockMvc.perform(get("/inbox")
                .with(user("navadmin@example.com").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserCannotAccessHome() throws Exception {
        mockMvc.perform(get("/home"))
                .andExpect(status().is3xxRedirection());
    }

    // Test accounts
    private void createAccount(String email, UserRole role) {
        AppUser account = new AppUser();
        account.setFirstName("Test");
        account.setLastName(role.name());
        account.setEmail(email);
        account.setPassword(passwordEncoder.encode("TestPassword123"));
        account.setRole(role);

        userRepository.save(account);
    }
}
