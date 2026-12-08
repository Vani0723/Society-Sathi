package com.societystaff.repository;

import com.societystaff.model.Society;
import com.societystaff.model.SocietyContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SocietyContactRepository extends JpaRepository<SocietyContact, Long> {
    List<SocietyContact> findBySocietyOrderByCategoryAscNameAsc(Society society);
}
