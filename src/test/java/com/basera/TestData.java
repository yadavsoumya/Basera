package com.basera;

import org.springframework.jdbc.core.simple.JdbcClient;

/** Test rows sit in the empty South Pacific and belong to @basera.test users, so cleaning up touches nothing else. */
public class TestData {

	public static final double LAT = -45;

	public static final double LNG = -130;

	private final JdbcClient jdbc;

	public TestData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void clean() {
		jdbc.sql("delete from users where email like '%@basera.test'").update();
		jdbc.sql("delete from colleges where city = 'Basera Test'").update();
		jdbc.sql("delete from auth_attempts").update();
	}

	public long user(String name, String role, String passwordHash) {
		return jdbc.sql("""
				insert into users (email, password_hash, role) values (:email, :hash, :role) returning id
				""")
			.param("email", name + "@basera.test")
			.param("hash", passwordHash)
			.param("role", role)
			.query(Long.class)
			.single();
	}

	public long college() {
		return jdbc.sql("""
				insert into colleges (name, city, latitude, longitude) values ('Pacific College', 'Basera Test', :lat, :lng)
				returning id
				""").param("lat", LAT).param("lng", LNG).query(Long.class).single();
	}

	/** One degree of latitude is about 111 km, so 0.01 is about 1.1 km. */
	public long hostel(long owner, String name, String gender, double degreesNorth, String status) {
		return jdbc.sql("""
				insert into hostels (owner_id, name, address, gender, phone, amenities, latitude, longitude, status, version)
				values (:owner, :name, '1 Sea Road', :gender, '9999999999', 'Wi-Fi', :lat, :lng, :status, 0) returning id
				""")
			.param("owner", owner)
			.param("name", name)
			.param("gender", gender)
			.param("lat", LAT + degreesNorth)
			.param("lng", LNG)
			.param("status", status)
			.query(Long.class)
			.single();
	}

	public long room(long hostel, int sharing, int rent, int total, int free, int hoursOld) {
		return jdbc.sql("""
				insert into room_types (hostel_id, sharing, monthly_rent, total_beds, available_beds, confirmed_at)
				values (:hostel, :sharing, :rent, :total, :free, now() - make_interval(hours => :hours)) returning id
				""")
			.param("hostel", hostel)
			.param("sharing", sharing)
			.param("rent", rent)
			.param("total", total)
			.param("free", free)
			.param("hours", hoursOld)
			.query(Long.class)
			.single();
	}

}
