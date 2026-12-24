package com.basera.hostel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Real places in and around India from OpenStreetMap that may not be listed on Basera.
 * shortcut: a copy that slowly gets old, download it again (see README) every few months.
 */
@Component
class MapPlaces {

	static final int LIMIT = 50;

	/** {@code phone} is empty when nobody has added it. */
	record Place(String name, PlaceType type, double latitude, double longitude, String phone, double distanceMetres) {

		public String dialled() {
			return phone.replaceAll("[^+0-9]", "");
		}

	}

	private final List<Place> places;

	MapPlaces() throws IOException {
		places = new ClassPathResource("map-places.tsv").getContentAsString(StandardCharsets.UTF_8).lines().map(line -> {
			String[] part = line.split("\t", -1);
			return new Place(part[3], PlaceType.valueOf(part[2]), Double.parseDouble(part[0]), Double.parseDouble(part[1]), part[4], 0);
		}).toList();
	}

	/** Nearest first, without the places already listed on Basera. */
	List<Place> near(double latitude, double longitude, SearchForm filters, List<HostelSearch.Result> listed) {
		Set<String> names = listed.stream().map(hostel -> hostel.name().toLowerCase(Locale.ROOT))
			.collect(Collectors.toSet());
		return places.stream()
			.filter(place -> filters.type() == null || place.type() == filters.type())
			.map(place -> new Place(place.name(), place.type(), place.latitude(), place.longitude(), place.phone(),
					metres(latitude, longitude, place.latitude(), place.longitude())))
			.filter(place -> place.distanceMetres() <= filters.km() * 1000)
			.filter(place -> !names.contains(place.name().toLowerCase(Locale.ROOT)))
			.sorted(Comparator.comparingDouble(Place::distanceMetres))
			.limit(LIMIT)
			.toList();
	}

	/** Haversine formula. */
	static double metres(double lat1, double lng1, double lat2, double lng2) {
		double a = Math.pow(Math.sin(Math.toRadians(lat2 - lat1) / 2), 2) + Math.cos(Math.toRadians(lat1))
				* Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(Math.toRadians(lng2 - lng1) / 2), 2);
		return 2 * 6_371_000 * Math.asin(Math.min(1, Math.sqrt(a)));
	}

}
