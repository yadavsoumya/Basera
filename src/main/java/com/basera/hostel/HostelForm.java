package com.basera.hostel;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record HostelForm(
		@NotBlank @Size(max = 150) String name,
		@NotBlank @Size(max = 300) String address,
		@NotNull(message = "Choose the type of place") PlaceType type,
		@NotNull Gender gender,
		@NotNull @Pattern(regexp = PHONE, message = "Enter a phone number, digits only") String phone,
		@Size(max = 500) String amenities,
		@NotNull(message = "Place the pin on the map") @DecimalMin("-90") @DecimalMax("90") Double latitude,
		@NotNull(message = "Place the pin on the map") @DecimalMin("-180") @DecimalMax("180") Double longitude) {

	static final String PHONE = "\\+?[0-9][0-9 ]{8,17}[0-9]";

}
