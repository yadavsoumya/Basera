package com.basera.hostel;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "hostels")
class Hostel {

	enum Status { PENDING, APPROVED, REJECTED }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	Long ownerId;

	String name;

	String address;

	@Enumerated(EnumType.STRING)
	PlaceType type;

	@Enumerated(EnumType.STRING)
	Gender gender;

	String phone;

	String amenities;

	double latitude;

	double longitude;

	@Enumerated(EnumType.STRING)
	Status status = Status.PENDING;

	@Version
	int version;

	@OneToMany(mappedBy = "hostel")
	@OrderBy("sharing, id")
	List<RoomType> rooms = new ArrayList<>();

	@OneToMany(mappedBy = "hostel")
	@OrderBy("id")
	List<HostelPhoto> photos = new ArrayList<>();

	protected Hostel() {
	}

	Hostel(Long ownerId, HostelForm form) {
		this.ownerId = ownerId;
		apply(form);
	}

	/** An approved hostel needs approval again if what the admin checked has changed. */
	void apply(HostelForm form) {
		boolean identityChanged = !form.name().strip().equals(name) || !form.address().strip().equals(address)
				|| form.type() != type || form.latitude() != latitude || form.longitude() != longitude;
		if (identityChanged || status == Status.REJECTED) {
			status = Status.PENDING;
		}
		name = form.name().strip();
		address = form.address().strip();
		type = form.type();
		gender = form.gender();
		phone = form.phone().strip();
		amenities = form.amenities() == null ? "" : form.amenities().strip();
		latitude = form.latitude();
		longitude = form.longitude();
	}

}
