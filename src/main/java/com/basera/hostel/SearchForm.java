package com.basera.hostel;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

record SearchForm(
		Long collegeId,
		@DecimalMin("-90") @DecimalMax("90") Double lat,
		@DecimalMin("-180") @DecimalMax("180") Double lng,
		@Min(1) @Max(50) Integer km,
		@Min(1) Integer maxRent,
		Gender gender,
		@Min(1) @Max(20) Integer sharing,
		Boolean freeOnly) {

	SearchForm {
		km = km == null ? 3 : km;
	}

}
