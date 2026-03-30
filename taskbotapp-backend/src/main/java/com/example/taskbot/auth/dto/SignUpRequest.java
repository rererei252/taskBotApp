package com.example.taskbot.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @NotBlank(message = "ユーザー名を入力してください。")
        @Size(max = 20, message = "ユーザー名は20文字以内で入力してください。")
        @Pattern(
                regexp = "^[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}A-Za-z\\s]+$",
                message = "ユーザー名は日本語・英字・空白のみ使用できます。"
        )
        String username,

        @NotBlank(message = "メールアドレスを入力してください。")
        @Email(message = "メールアドレスの形式が正しくありません。")
        @Size(max = 255, message = "メールアドレスは255文字以内で入力してください。")
        String email,

        @NotBlank(message = "パスワードを入力してください。")
        @Size(min = 8, max = 20, message = "パスワードは8〜20文字で入力してください。")
        @Pattern(
                regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d._-]{8,20}$",
                message = "パスワードは英字と数字を含めてください。使用できる記号は . _ - のみです。"
        )
        String password
) {
}
