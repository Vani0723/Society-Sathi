package com.societystaff.repository;

import com.societystaff.model.Society;
import com.societystaff.model.StaffCategory;
import com.societystaff.model.StaffProfile;
import com.societystaff.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StaffProfileRepository extends JpaRepository<StaffProfile, Long> {

    Optional<StaffProfile> findByUser(User user);

    Optional<StaffProfile> findByUserId(Long userId);

    Optional<StaffProfile> findByUser_Phone(String phone);

    List<StaffProfile> findByCategory(StaffCategory category);

    @Query("select s from StaffProfile s join s.societies soc where soc = :society order by s.user.name")
    List<StaffProfile> findServing(@Param("society") Society society);

    @Query("""
            select s from StaffProfile s join s.user u
            where lower(u.name) like lower(concat('%', :q, '%')) or u.phone like concat('%', :q, '%')
            order by u.name""")
    List<StaffProfile> searchByNameOrPhone(@Param("q") String q);
}
