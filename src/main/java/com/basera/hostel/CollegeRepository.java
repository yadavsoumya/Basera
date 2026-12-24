package com.basera.hostel;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface CollegeRepository extends JpaRepository<College, Long> {

	List<College> findAllByOrderByCityAscNameAsc();

}
