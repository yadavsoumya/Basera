package com.basera.hostel;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface HostelPhotoRepository extends JpaRepository<HostelPhoto, Long> {

	@EntityGraph(attributePaths = "hostel")
	Optional<HostelPhoto> findWithHostelById(Long id);

	long countByHostelId(Long hostelId);

}
