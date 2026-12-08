package com.societystaff.repository;

import com.societystaff.model.Amenity;
import com.societystaff.model.Society;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AmenityRepository extends JpaRepository<Amenity, Long> {
    List<Amenity> findBySocietyOrderByNameAsc(Society society);
}
