package com.societystaff.repository;

import com.societystaff.model.AccountStatus;
import com.societystaff.model.Role;
import com.societystaff.model.Society;
import com.societystaff.model.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByPhone(String phone);

    boolean existsByPhone(String phone);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    boolean existsBySocietyAndRoleAndStatusAndFlatNumberIgnoreCase(Society society, Role role, AccountStatus status, String flatNumber);

    List<User> findBySocietyAndRoleAndStatusAndFlatNumberIgnoreCase(Society society, Role role, AccountStatus status, String flatNumber);

    List<User> findBySocietyAndRoleOrderByNameAsc(Society society, Role role);

    List<User> findBySocietyAndRoleAndStatusOrderByCreatedAtAsc(Society society, Role role, AccountStatus status);

    long countBySocietyAndRoleAndStatus(Society society, Role role, AccountStatus status);

    /** Loads the society too, because the current user is used outside the transaction that loaded it. */
    @EntityGraph(attributePaths = "society")
    Optional<User> findWithSocietyById(Long id);
}
