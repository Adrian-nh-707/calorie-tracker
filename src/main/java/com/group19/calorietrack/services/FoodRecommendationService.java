package com.group19.calorietrack.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class FoodRecommendationService {

    private static final Logger logger =
            LoggerFactory.getLogger(FoodRecommendationService.class);

    private final FatSecretService fatSecretService;

    public FoodRecommendationService(FatSecretService fatSecretService) {
        this.fatSecretService = fatSecretService;
    }

    public record Food(
            String name,
            int calories,
            int protein,
            String recipeId,
            String imageUrl) {

        // Preserve compatibility with existing three-argument constructors.
        public Food(String name, int calories, int protein) {
            this(name, calories, protein, null, null);
        }
    }

    public record Recommendation(
            Food food,
            int matchScore,
            String reason) {}

    // Retrieve recipes from FatSecret and rank them by nutritional suitability.
    public List<Food> getRecommendations(
            int remainingCalories,
            int remainingProtein) {

        if (remainingCalories <= 0) {
            return List.of();
        }

        try {
            Map<?, ?> response = fatSecretService.searchRecipes(
                    "high protein",
                    0
            );

            List<Food> foods = extractFoods(response);

            return foods.stream()
                    .filter(food ->
                            food.calories() > 0
                            && food.calories() <= remainingCalories)
                    .sorted((food1, food2) ->
                            Double.compare(
                                    calculateScore(
                                            food2,
                                            remainingCalories,
                                            remainingProtein),
                                    calculateScore(
                                            food1,
                                            remainingCalories,
                                            remainingProtein)))
                    .limit(5)
                    .toList();

        } catch (Exception e) {
            logger.warn("Unable to retrieve FatSecret recommendations.", e);
            return List.of();
        }
    }

    // Convert FatSecret recipe data into Food objects.
    private List<Food> extractFoods(Map<?, ?> response) {

        List<Food> foods = new ArrayList<>();

        if (response == null) {
            return foods;
        }

        Object recipesObject = response.get("recipes");

        if (!(recipesObject instanceof Map<?, ?> recipes)) {
            return foods;
        }

        Object recipeObject = recipes.get("recipe");

        List<?> recipesList;

        if (recipeObject instanceof List<?> list) {
            recipesList = list;
        } else if (recipeObject instanceof Map<?, ?> recipe) {
            recipesList = List.of(recipe);
        } else {
            return foods;
        }

        for (Object item : recipesList) {

            if (!(item instanceof Map<?, ?> recipe)) {
                continue;
            }

            Object nutritionObject = recipe.get("recipe_nutrition");

            if (!(nutritionObject instanceof Map<?, ?> nutrition)) {
                continue;
            }

            String name = stringValue(recipe.get("recipe_name"));
            String id = stringValue(recipe.get("recipe_id"));
            String imageUrl = stringValue(recipe.get("recipe_image"));

            Integer calories = integerValue(nutrition.get("calories"));
            Integer protein = integerValue(nutrition.get("protein"));

            if (name == null || id == null || imageUrl == null
                    || calories == null || protein == null
                    || calories <= 0 || protein < 0
                    || !isValidImageUrl(imageUrl)) {
                continue;
            }

            foods.add(new Food(
                    name,
                    calories,
                    protein,
                    id,
                    imageUrl
            ));
        }

        return foods;
    }

    private String stringValue(Object value) {
        if (value == null) {
            return null;
        }

        String result = value.toString().trim();

        return result.isEmpty() ? null : result;
    }

    private Integer integerValue(Object value) {
        if (value == null) {
            return null;
        }

        try {
            double number = Double.parseDouble(value.toString());

            if (!Double.isFinite(number) || number < 0) {
                return null;
            }

            return (int) Math.round(number);

        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean isValidImageUrl(String url) {
        try {
            java.net.URI uri = java.net.URI.create(url);

            String host = uri.getHost();

            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && (host.equals("fatsecret.com")
                    || host.endsWith(".fatsecret.com")
                    || host.equals("ftscrt.com")
                    || host.endsWith(".ftscrt.com"));

        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // Add match scores and explanations to recommended foods.
    public List<Recommendation> getRecommendationDetails(
            int remainingCalories,
            int remainingProtein) {

        List<Food> recommendedFoods = getRecommendations(
                remainingCalories,
                remainingProtein
        );

        List<Recommendation> details = new ArrayList<>();

        for (Food food : recommendedFoods) {

            double score = calculateScore(
                    food,
                    remainingCalories,
                    remainingProtein
            );

            int matchScore = (int) Math.round(score * 100);
            matchScore = Math.max(0, Math.min(100, matchScore));

            String reason = getRecommendationReason(
                    food,
                    remainingProtein
            );

            details.add(new Recommendation(food, matchScore, reason));
        }

        return details;
    }

    // Calculate how well a food matches the user's remaining goals.
    private double calculateScore(
            Food food,
            int remainingCalories,
            int remainingProtein) {

        double calorieScore = 1.0 -
                Math.abs(remainingCalories - food.calories())
                / (double) remainingCalories;

        double proteinScore;

        if (remainingProtein > 0) {
            proteinScore = Math.min(
                    food.protein(),
                    remainingProtein
            ) / (double) remainingProtein;
        } else {
            proteinScore = 0;
        }

        return 0.4 * calorieScore + 0.6 * proteinScore;
    }

    // Explain why a food was recommended.
    private String getRecommendationReason(
            Food food,
            int remainingProtein) {

        if (remainingProtein <= 0) {
            return "Fits your remaining calorie budget.";
        }

        if (food.protein() >= remainingProtein) {
            return "Meets your remaining protein target.";
        }

        if (food.protein() >= remainingProtein * 0.75) {
            return "Provides most of your remaining protein.";
        }

        if (food.protein() > 0) {
            return "Adds protein while staying within your calorie budget.";
        }

        return "Fits your remaining calorie budget.";
    }
}