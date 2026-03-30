package com.example.taskbot.account.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileUpdateRequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void usernameLongerThan20ShouldBeRejected() {
        ProfileUpdateRequest request = new ProfileUpdateRequest(
                "abcdefghijklmnopqrstu",
                "test@example.com",
                "message",
                null
        );

        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("username")));
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().equals("ユーザー名は20文字以内で入力してください。")));
    }

    @Test
    void validProfileUpdateShouldPass() {
        ProfileUpdateRequest request = new ProfileUpdateRequest(
                "山田 花子",
                "test@example.com",
                "よろしくお願いします。",
                "https://example.com/image.png"
        );

        var violations = validator.validate(request);

        assertEquals(0, violations.size());
    }
}
