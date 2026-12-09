package io.github.biswajitsarkarsystems.employeeapi.repository;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Employee;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.lang.Nullable;

public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {

    @Override
    @EntityGraph(attributePaths = {"department", "manager"})
    Page<Employee> findAll(@Nullable Specification<Employee> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"department", "manager"})
    Optional<Employee> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"department", "manager"})
    Optional<Employee> findWithDetailsByIdAndDeletedAtIsNull(Long id);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    boolean existsByWorkEmailIgnoreCase(String workEmail);

    boolean existsByEmployeeCodeIgnoreCaseAndIdNot(String employeeCode, Long id);

    boolean existsByWorkEmailIgnoreCaseAndIdNot(String workEmail, Long id);

    long countByDepartmentIdAndDeletedAtIsNull(Long departmentId);

    Optional<Employee> findByWorkEmailIgnoreCaseAndDeletedAtIsNull(String workEmail);
}