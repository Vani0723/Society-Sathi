package com.societystaff.repository;

import com.societystaff.model.PushSubscription;
import com.societystaff.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    List<PushSubscription> findByUserId(Long userId);

    @Transactional
    @Modifying
    @Query("delete from PushSubscription p where p.endpoint = :endpoint")
    int deleteByEndpoint(@Param("endpoint") String endpoint);

    @Transactional
    @Modifying
    @Query("delete from PushSubscription p where p.user = :user")
    int deleteByUser(@Param("user") User user);
}
