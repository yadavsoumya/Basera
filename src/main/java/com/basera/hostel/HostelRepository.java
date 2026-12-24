package com.basera.hostel;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface HostelRepository extends JpaRepository<Hostel, Long> {

	Optional<Hostel> findByIdAndStatus(Long id, Hostel.Status status);

	Optional<Hostel> findByIdAndOwnerId(Long id, Long ownerId);

	List<Hostel> findByOwnerIdOrderByName(Long ownerId);

	List<Hostel> findByIdInAndStatusOrderByName(List<Long> ids, Hostel.Status status);

	List<Hostel> findByStatusOrderById(Hostel.Status status);

}
