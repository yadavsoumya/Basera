package com.basera.hostel;

public enum Gender {

	BOYS("Boys"), GIRLS("Girls"), COED("Co-ed");

	private final String label;

	Gender(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}

}
