package com.example.taskbot.auth.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignUpRequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void usernameWithSymbolsShouldBeRejected() {
        SignUpRequest request = new SignUpRequest(
                "user_01",
                "test@example.com",
                "password1"
        );

        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("username")));
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().equals("ユーザー名は日本語・英字・空白のみ使用できます。")));
    }

    @Test
    void validJapaneseUsernameShouldPass() {
        SignUpRequest request = new SignUpRequest(
                "山田 太郎",
                "test@example.com",
                "password1"
        );

        var violations = validator.validate(request);

        assertEquals(0, violations.size());
    }
}
