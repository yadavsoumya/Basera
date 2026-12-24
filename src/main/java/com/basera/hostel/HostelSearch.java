package com.basera.hostel;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class HostelSearch {

	static final int LIMIT = 100;

	/** {@code freeBeds} is null when every matching count is too old to trust. */
	record Result(Long id, String name, String address, PlaceType type, Gender gender, double latitude, double longitude,
			double distanceMetres, int minRent, Integer freeBeds, String age) {
	}

	private final JdbcClient jdbc;

	HostelSearch(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Approved hostels around a point, nearest first. Rent and beds cover only the room types that match. */
	List<Result> near(double latitude, double longitude, SearchForm filters) {
		Instant now = Instant.now();
		return jdbc.sql("""
				with here as (
					select extensions.st_setsrid(extensions.st_makepoint(:lng, :lat), 4326)::extensions.geography as point
				)
				select h.id, h.name, h.address, h.type, h.gender, h.latitude, h.longitude,
					min(extensions.st_distance(h.location, here.point)) as distance,
					min(r.monthly_rent) as min_rent,
					sum(r.available_beds) filter (where r.confirmed_at > :cutoff) as free_beds,
					min(r.confirmed_at) filter (where r.confirmed_at > :cutoff) as confirmed_at
				from hostels h
				cross join here
				join room_types r on r.hostel_id = h.id
				where h.status = 'APPROVED'
					and extensions.st_dwithin(h.location, here.point, :metres)
					and (cast(:type as varchar) is null or h.type = :type)
					and (cast(:gender as varchar) is null or h.gender = :gender)
					and (cast(:maxRent as integer) is null or r.monthly_rent <= :maxRent)
					and (cast(:sharing as integer) is null or r.sharing = :sharing)
					and (not :freeOnly or (r.available_beds > 0 and r.confirmed_at > :cutoff))
				group by h.id
				order by distance, h.id
				limit :limit
				""")
			.param("lat", latitude)
			.param("lng", longitude)
			.param("cutoff", Timestamp.from(now.minus(HostelView.TRUSTED_FOR)))
			.param("metres", filters.km() * 1000)
			.param("type", filters.type() == null ? null : filters.type().name())
			.param("gender", filters.gender() == null ? null : filters.gender().name())
			.param("maxRent", filters.maxRent())
			.param("sharing", filters.sharing())
			.param("freeOnly", Boolean.TRUE.equals(filters.freeOnly()))
			.param("limit", LIMIT)
			.query((row, n) -> {
				Timestamp confirmed = row.getTimestamp("confirmed_at");
				return new Result(row.getLong("id"), row.getString("name"), row.getString("address"),
						PlaceType.valueOf(row.getString("type")),
						Gender.valueOf(row.getString("gender")), row.getDouble("latitude"), row.getDouble("longitude"),
						row.getDouble("distance"), row.getInt("min_rent"),
						confirmed == null ? null : row.getInt("free_beds"), confirmed == null ? null
								: HostelView.ago(Duration.between(confirmed.toInstant(), now)));
			})
			.list();
	}

}
