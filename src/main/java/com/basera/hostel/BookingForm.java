package com.basera.hostel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record BookingForm(
		@NotBlank(message = "Enter your name") @Size(max = 100) String name,
		@NotNull @Pattern(regexp = HostelForm.PHONE, message = "Enter a phone number, digits only") String phone) {
}
