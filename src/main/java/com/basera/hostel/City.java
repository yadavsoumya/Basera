package com.basera.hostel;

import java.util.Arrays;
import java.util.Optional;

/** Cities to search from without sharing a location. The point is the city centre. */
public enum City {

	AGRA("Agra", 27.177, 78.008),
	AHMEDABAD("Ahmedabad", 23.023, 72.571),
	AMRITSAR("Amritsar", 31.634, 74.872),
	BENGALURU("Bengaluru", 12.972, 77.594),
	BHOPAL("Bhopal", 23.260, 77.413),
	BHUBANESWAR("Bhubaneswar", 20.296, 85.825),
	CHANDIGARH("Chandigarh", 30.733, 76.779),
	CHENNAI("Chennai", 13.083, 80.271),
	COIMBATORE("Coimbatore", 11.017, 76.956),
	CUTTACK("Cuttack", 20.463, 85.883),
	DEHRADUN("Dehradun", 30.317, 78.032),
	DELHI("Delhi", 28.614, 77.209),
	GURUGRAM("Gurugram", 28.459, 77.027),
	GUWAHATI("Guwahati", 26.145, 91.736),
	HYDERABAD("Hyderabad", 17.385, 78.487),
	INDORE("Indore", 22.720, 75.858),
	JAIPUR("Jaipur", 26.912, 75.787),
	KANPUR("Kanpur", 26.450, 80.332),
	KOCHI("Kochi", 9.931, 76.267),
	KOLKATA("Kolkata", 22.573, 88.364),
	KOTA("Kota", 25.214, 75.865),
	LUCKNOW("Lucknow", 26.847, 80.946),
	MANIPAL("Manipal", 13.352, 74.793),
	MUMBAI("Mumbai", 19.076, 72.878),
	MYSURU("Mysuru", 12.296, 76.639),
	NAGPUR("Nagpur", 21.146, 79.088),
	NOIDA("Noida", 28.570, 77.321),
	PATNA("Patna", 25.594, 85.138),
	PRAYAGRAJ("Prayagraj", 25.436, 81.846),
	PUNE("Pune", 18.520, 73.857),
	RAIPUR("Raipur", 21.251, 81.630),
	RANCHI("Ranchi", 23.344, 85.310),
	ROURKELA("Rourkela", 22.260, 84.854),
	SURAT("Surat", 21.170, 72.831),
	THIRUVANANTHAPURAM("Thiruvananthapuram", 8.524, 76.937),
	VARANASI("Varanasi", 25.318, 82.974),
	VELLORE("Vellore", 12.917, 79.133),
	VISAKHAPATNAM("Visakhapatnam", 17.687, 83.219);

	private final String label;

	final double latitude;

	final double longitude;

	City(String label, double latitude, double longitude) {
		this.label = label;
		this.latitude = latitude;
		this.longitude = longitude;
	}

	public String getLabel() {
		return label;
	}

	static Optional<City> named(String name) {
		return Arrays.stream(values()).filter(city -> city.name().equals(name)).findFirst();
	}

}
