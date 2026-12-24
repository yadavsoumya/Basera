package com.basera.hostel;

import java.time.Duration;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/** A booking is a request. A bed is taken only when the owner accepts it. */
@Service
class BookingService {

	static final int MAX_OPEN = 5;

	record Booking(Long id, Long hostelId, String hostelName, String hostelPhone, PlaceType type, int sharing, int monthlyRent,
			String name, String phone, String status, long ageSeconds) {

		public String age() {
			return HostelView.ago(Duration.ofSeconds(ageSeconds));
		}

	}

	private static final String SELECT = """
			select b.id, h.id as hostel_id, h.name as hostel_name, h.phone as hostel_phone, h.type, r.sharing, r.monthly_rent,
				b.name, b.phone, b.status, extract(epoch from now() - b.created_at)::bigint as age_seconds
			from bookings b join room_types r on r.id = b.room_type_id join hostels h on h.id = r.hostel_id
			""";

	private final JdbcClient jdbc;

	BookingService(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Returns false if the student already asked for this room or has too many open requests. */
	boolean request(Long userId, Long roomId, BookingForm form) {
		return jdbc.sql("""
				insert into bookings (user_id, room_type_id, name, phone, status)
				select :user, :room, :name, :phone, 'PENDING'
				where (select count(*) from bookings where user_id = :user and status = 'PENDING') < :max
				on conflict do nothing
				""")
			.param("user", userId)
			.param("room", roomId)
			.param("name", form.name().strip())
			.param("phone", form.phone())
			.param("max", MAX_OPEN)
			.update() == 1;
	}

	void cancel(Long userId, Long id) {
		jdbc.sql("delete from bookings where id = :id and user_id = :user and status = 'PENDING'")
			.param("id", id)
			.param("user", userId)
			.update();
	}

	List<Booking> madeBy(Long userId) {
		return jdbc.sql(SELECT + "where b.user_id = :user order by b.id desc")
			.param("user", userId)
			.query(Booking.class)
			.list();
	}

	/** Open requests first, then those accepted in the last 30 days. */
	List<Booking> forOwner(Long ownerId) {
		return jdbc.sql(SELECT + """
				where h.owner_id = :owner and (b.status = 'PENDING'
					or b.status = 'ACCEPTED' and b.created_at > now() - interval '30 days')
				order by b.status desc, b.id
				""").param("owner", ownerId).query(Booking.class).list();
	}

	/** Returns false if the request is no longer open, is not for this owner, or no bed is free. */
	@Transactional
	boolean decide(Long ownerId, Long id, boolean accept) {
		// The request is claimed first, so two taps on Accept cannot take two beds.
		int changed = jdbc.sql("""
				update bookings b set status = :status from room_types r join hostels h on h.id = r.hostel_id
				where r.id = b.room_type_id and h.owner_id = :owner and b.id = :id and b.status = 'PENDING'
				""").param("status", accept ? "ACCEPTED" : "DECLINED").param("owner", ownerId).param("id", id).update();
		if (changed == 1 && accept) {
			// confirmed_at stays: accepting one student does not mean the owner counted the beds.
			changed = jdbc.sql("""
					update room_types set available_beds = available_beds - 1
					where id = (select room_type_id from bookings where id = :id) and available_beds > 0
					""").param("id", id).update();
			if (changed == 0) {
				TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
			}
		}
		return changed == 1;
	}

}
