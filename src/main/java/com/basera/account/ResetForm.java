package com.basera.account;

import jakarta.validation.constraints.NotBlank;

record ResetForm(@NotBlank String token, @ValidPassword String password) {
}
