package io.github.biswajitsarkarsystems.employeeapi.repository;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsernameIgnoreCase(String username);

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    Optional<UserAccount> findByEmployeeId(Long employeeId);

    @Query("""
            SELECT u FROM UserAccount u
            LEFT JOIN FETCH u.employee
            WHERE LOWER(u.username) = LOWER(:identifier)
               OR LOWER(u.email) = LOWER(:identifier)
            """)
    Optional<UserAccount> findByUsernameOrEmailWithEmployee(@Param("identifier") String identifier);

    @Query("""
            SELECT u FROM UserAccount u
            LEFT JOIN FETCH u.employee
            WHERE u.id = :id
            """)
    Optional<UserAccount> findByIdWithEmployee(@Param("id") Long id);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmployeeId(Long employeeId);

    boolean existsByEmployeeIdAndIdNot(Long employeeId, Long id);
}