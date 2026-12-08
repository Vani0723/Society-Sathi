package com.societystaff.repository;

import com.societystaff.model.Amenity;
import com.societystaff.model.AmenityMembership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AmenityMembershipRepository extends JpaRepository<AmenityMembership, Long> {

    List<AmenityMembership> findByAmenityOrderByFlatNumberAsc(Amenity amenity);

    Optional<AmenityMembership> findByAmenityAndFlatNumber(Amenity amenity, String flatNumber);

    List<AmenityMembership> findByAmenity(Amenity amenity);

    long countByAmenityAndApprovedTrue(Amenity amenity);

    long countByAmenityAndApprovedFalse(Amenity amenity);

    void deleteByAmenity(Amenity amenity);
}
