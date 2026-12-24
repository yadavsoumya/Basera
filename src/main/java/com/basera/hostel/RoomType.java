package com.basera.hostel;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Read and inserted through JPA. Changes go through SQL in HostelService, so a stale copy never overwrites a bed count. */
@Entity
@Table(name = "room_types")
class RoomType {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	Hostel hostel;

	int sharing;

	int monthlyRent;

	int totalBeds;

	int availableBeds;

	Instant confirmedAt;

	protected RoomType() {
	}

	RoomType(Hostel hostel, RoomForm form) {
		this.hostel = hostel;
		this.sharing = form.sharing();
		this.monthlyRent = form.monthlyRent();
		this.totalBeds = form.totalBeds();
		this.availableBeds = form.availableBeds();
		this.confirmedAt = Instant.now();
	}

}
