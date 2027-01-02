package com.basera.hostel;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** What pages show about a hostel. */
record HostelView(Long id, String name, String address, PlaceType type, Gender gender, String phone, String amenities, double latitude,
		double longitude, Hostel.Status status, int version, List<Room> rooms, List<Long> photoIds) {

	static final Duration TRUSTED_FOR = Duration.ofHours(48);

	static HostelView of(Hostel h) {
		return new HostelView(h.id, h.name, h.address, h.type, h.gender, h.phone, h.amenities, h.latitude, h.longitude,
				h.status, h.version, h.rooms.stream().map(Room::of).toList(),
				h.photos.stream().map(photo -> photo.id).toList());
	}

	/** One of the made-up places from V6__demo_places.sql. */
	public boolean demo() {
		return name.endsWith(" (demo)");
	}

	record Room(Long id, int sharing, int monthlyRent, int totalBeds, int availableBeds, boolean stale, String age) {

		/** An old count is not trusted, so students can still ask. */
		public boolean full() {
			return !stale && availableBeds == 0;
		}

		static Room of(RoomType r) {
			Duration age = Duration.between(r.confirmedAt, Instant.now());
			return new Room(r.id, r.sharing, r.monthlyRent, r.totalBeds, r.availableBeds,
					age.compareTo(TRUSTED_FOR) >= 0, ago(age));
		}

	}

	static String ago(Duration age) {
		if (age.toMinutes() < 1) {
			return "just now";
		}
		if (age.toHours() < 1) {
			return plural(age.toMinutes(), "minute");
		}
		return age.toDays() < 1 ? plural(age.toHours(), "hour") : plural(age.toDays(), "day");
	}

	private static String plural(long n, String unit) {
		return n + " " + unit + (n == 1 ? "" : "s") + " ago";
	}

}
