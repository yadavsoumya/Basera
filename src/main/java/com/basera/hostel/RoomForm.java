package com.basera.hostel;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

record RoomForm(
		@NotNull @Min(1) @Max(20) Integer sharing,
		@NotNull @Min(1) @Max(1_000_000) Integer monthlyRent,
		@NotNull @Min(1) @Max(10_000) Integer totalBeds,
		@Min(0) Integer availableBeds) {
}
