package com.souqsayarat.support;

public final class ApiTestRequests {

    /**
     * Prevents construction because the class only builds HTTP test payloads.
     */
    private ApiTestRequests() {
    }

    /**
     * Builds a valid local dealer registration JSON payload.
     *
     * @param name dealer display name
     * @param email unique dealer email
     * @return serialized registration request
     */
    public static String registration(String name, String email) {
        return """
                {
                  "name": "%s",
                  "email": "%s",
                  "password": "password123",
                  "phone": "+963944000000",
                  "city": "Damascus"
                }
                """.formatted(name, email);
    }

    /**
     * Builds a valid listing creation or update JSON payload.
     *
     * @param make vehicle make
     * @param model vehicle model
     * @return serialized listing request
     */
    public static String listing(String make, String model) {
        return """
                {
                  "make": "%s",
                  "model": "%s",
                  "year": 2022,
                  "priceUsd": 12500.00,
                  "mileageKm": 45000,
                  "city": "Damascus",
                  "description": "System test listing",
                  "condition": "USED",
                  "fuelType": "PETROL",
                  "transmission": "AUTOMATIC",
                  "bodyType": "SEDAN"
                }
                """.formatted(make, model);
    }

    /**
     * Builds a valid messaging JSON payload.
     *
     * @param message message body
     * @return serialized message request
     */
    public static String message(String message) {
        return """
                {"message": "%s"}
                """.formatted(message);
    }
}
