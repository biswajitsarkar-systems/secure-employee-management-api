package io.github.biswajitsarkarsystems.employeeapi.repository;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Department;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    Optional<Department> findByCodeIgnoreCase(String code);
}