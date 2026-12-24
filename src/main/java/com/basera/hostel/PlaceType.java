package com.basera.hostel;

/** {@code per} is what the price covers, {@code color} is the pin on the map. */
public enum PlaceType {

	HOSTEL("Hostel", "Hostels", "a month", "#d0342c"), HOTEL("Hotel", "Hotels", "a night", "#1f66c1"),
	FLAT("Flat", "Flats", "a month", "#f5b82e");

	private final String label;

	private final String plural;

	private final String per;

	private final String color;

	PlaceType(String label, String plural, String per, String color) {
		this.label = label;
		this.plural = plural;
		this.per = per;
		this.color = color;
	}

	public String getLabel() {
		return label;
	}

	public String getPlural() {
		return plural;
	}

	public String getPer() {
		return per;
	}

	public String getColor() {
		return color;
	}

	/** CSS variables. White text cannot be read on yellow. */
	public String getStyle() {
		return "--type:" + color + ";--on-type:" + (this == FLAT ? "#16323a" : "#fff");
	}

}
