package com.basera.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record RegisterForm(
		Boolean owner,
		@NotBlank @Email @Size(max = 254) String email,
		@ValidPassword String password) {
}
