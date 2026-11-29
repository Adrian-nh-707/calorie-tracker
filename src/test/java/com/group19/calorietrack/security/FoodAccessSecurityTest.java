
package com.group19.calorietrack.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FoodAccessSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    // Block unauthorized page access
    @ParameterizedTest
    @ValueSource(strings = {"TRAINER", "ADMIN"})
    void restrictedRolesCannotAccessFoodPages(String role)
            throws Exception {

        String[] routes = {
            "/meals",
            "/meals/edit/1",
            "/foodsearch",
            "/food/viewFood",
            "/api/fatsecret/search",
            "/api/fatsecret/recipe"
        };

        for (String route : routes) {
            mockMvc.perform(get(route)
                    .with(user("test@example.com").roles(role)))
                    .andExpect(status().isForbidden());
        }
    }

    // Block unauthorized modifications
    @ParameterizedTest
    @ValueSource(strings = {"TRAINER", "ADMIN"})
    void restrictedRolesCannotModifyMeals(String role)
            throws Exception {

        String[] routes = {
            "/meals/add",
            "/meals/update/1",
            "/meals/delete/1",
            "/food/add"
        };

        for (String route : routes) {
            mockMvc.perform(post(route)
                    .with(user("test@example.com").roles(role))
                    .with(csrf()))
                    .andExpect(status().isForbidden());
        }
    }

    // Regular users retain access
    @Test
    void regularUserCanAccessFoodSearch() throws Exception {
        mockMvc.perform(get("/foodsearch")
                .with(user("test@example.com").roles("USER")))
                .andExpect(status().isOk());
    }

    @Test
    void regularUserCanAccessFatSecretEndpoint() throws Exception {
        mockMvc.perform(get("/api/fatsecret/search")
                .param("query", "")
                .with(user("test@example.com").roles("USER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthenticatedUserCannotAccessMeals() throws Exception {
        mockMvc.perform(get("/meals"))
                .andExpect(status().is3xxRedirection());
    }
}
