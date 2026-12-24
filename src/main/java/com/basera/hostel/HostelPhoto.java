package com.basera.hostel;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "hostel_photos")
class HostelPhoto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	Hostel hostel;

	String path;

	protected HostelPhoto() {
	}

	HostelPhoto(Hostel hostel, String path) {
		this.hostel = hostel;
		this.path = path;
	}

}
