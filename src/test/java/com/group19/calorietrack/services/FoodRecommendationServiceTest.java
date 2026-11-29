package com.group19.calorietrack.services;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FoodRecommendationServiceTest {

    @Mock
    private FatSecretService fatSecretService;

    private FoodRecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        recommendationService =
                new FoodRecommendationService(fatSecretService);
    }

    private Map<String, Object> createRecipe(
            String id, String name, int calories, int protein) {

        return Map.of(
            "recipe_id", id,
            "recipe_name", name,
            "recipe_image", "https://www.fatsecret.com/image.jpg",
            "recipe_nutrition", Map.of(
                "calories", String.valueOf(calories),
                "protein", String.valueOf(protein)
            )
        );
    }

    private Map<?, ?> createResponse(
            List<Map<String, Object>> recipes) {

        return Map.of(
            "recipes", Map.of("recipe", recipes)
        );
    }

    private Map<?, ?> createSingleRecipeResponse(
            Map<String, Object> recipe) {

        return Map.of(
            "recipes", Map.of("recipe", recipe)
        );
    }

    @Test
    void testZeroRemainingCalories() {
        assertTrue(
            recommendationService.getRecommendations(0, 40).isEmpty()
        );

        verifyNoInteractions(fatSecretService);
    }

    @Test
    void testNegativeRemainingCalories() {
        assertTrue(
            recommendationService.getRecommendations(-200, 40).isEmpty()
        );

        verifyNoInteractions(fatSecretService);
    }

    @Test
    void testFoodsStayWithinCalorieLimit() {
        doReturn(createResponse(List.of(
            createRecipe("1", "Food A", 300, 25),
            createRecipe("2", "Food B", 500, 40),
            createRecipe("3", "Food C", 700, 50)
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendations(400, 30);

        assertFalse(results.isEmpty());

        for (var food : results) {
            assertTrue(food.calories() <= 400);
        }
    }

    @Test
    void testNoFoodsFitBudget() {
        doReturn(createResponse(List.of(
            createRecipe("1", "Food A", 500, 30),
            createRecipe("2", "Food B", 700, 40)
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        assertTrue(
            recommendationService.getRecommendations(100, 30).isEmpty()
        );
    }

    @Test
    void testReturnsAtMostFiveFoods() {
        List<Map<String, Object>> recipes = List.of(
            createRecipe("1", "Food A", 200, 20),
            createRecipe("2", "Food B", 300, 25),
            createRecipe("3", "Food C", 400, 30),
            createRecipe("4", "Food D", 500, 35),
            createRecipe("5", "Food E", 600, 40),
            createRecipe("6", "Food F", 700, 45)
        );

        doReturn(createResponse(recipes))
                .when(fatSecretService)
                .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendations(1000, 50);

        assertEquals(5, results.size());
    }

    @Test
    void testRecommendationsAreSortedByScore() {
        doReturn(createResponse(List.of(
            createRecipe("1", "Lower Match", 300, 10),
            createRecipe("2", "Higher Match", 650, 30),
            createRecipe("3", "Middle Match", 500, 20)
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendations(700, 30);

        assertEquals(3, results.size());
        assertEquals("Higher Match", results.get(0).name());
        assertEquals("Middle Match", results.get(1).name());
        assertEquals("Lower Match", results.get(2).name());
    }

    @Test
    void testSingleRecipeResponseIsHandled() {
        Map<String, Object> recipe =
                createRecipe("1", "Single Recipe", 180, 20);

        doReturn(createSingleRecipeResponse(recipe))
                .when(fatSecretService)
                .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendations(200, 20);

        assertEquals(1, results.size());
        assertEquals("Single Recipe", results.get(0).name());
    }

    @Test
    void testInvalidRecipesAreIgnored() {
        Map<String, Object> invalidRecipe = Map.of(
            "recipe_id", "2",
            "recipe_name", "Invalid Recipe",
            "recipe_nutrition", Map.of(
                "calories", "200",
                "protein", "20"
            )
        );

        doReturn(createResponse(List.of(
            createRecipe("1", "Valid Recipe", 200, 20),
            invalidRecipe
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendations(300, 30);

        assertEquals(1, results.size());
        assertEquals("Valid Recipe", results.get(0).name());
    }

    @Test
    void testMatchScoreCalculation() {
        doReturn(createResponse(List.of(
            createRecipe("1", "Greek Yogurt", 180, 20)
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendationDetails(200, 20);

        assertEquals(1, results.size());
        assertEquals("Greek Yogurt", results.get(0).food().name());
        assertEquals(96, results.get(0).matchScore());
        assertEquals(
            "Meets your remaining protein target.",
            results.get(0).reason()
        );
    }

    @Test
    void testRecommendationDetailsStaySorted() {
        doReturn(createResponse(List.of(
            createRecipe("1", "Food A", 300, 10),
            createRecipe("2", "Food B", 650, 30),
            createRecipe("3", "Food C", 500, 20)
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        var details =
                recommendationService.getRecommendationDetails(700, 30);

        assertFalse(details.isEmpty());

        for (var detail : details) {
            assertTrue(detail.matchScore() >= 0);
            assertTrue(detail.matchScore() <= 100);
        }

        for (int i = 1; i < details.size(); i++) {
            assertTrue(
                details.get(i - 1).matchScore()
                >= details.get(i).matchScore()
            );
        }
    }

    @Test
    void testRecommendationReasonWithoutProteinGoal() {
        doReturn(createResponse(List.of(
            createRecipe("1", "Food A", 300, 20)
        )))
        .when(fatSecretService)
        .searchRecipes("high protein", 0);

        var results =
                recommendationService.getRecommendationDetails(700, 0);

        assertFalse(results.isEmpty());
        assertEquals(
            "Fits your remaining calorie budget.",
            results.get(0).reason()
        );
    }

    @Test
    void testApiFailureReturnsEmptyList() {
        when(fatSecretService.searchRecipes("high protein", 0))
                .thenThrow(new RuntimeException("API unavailable"));

        assertTrue(
            recommendationService.getRecommendations(700, 30).isEmpty()
        );
    }
}