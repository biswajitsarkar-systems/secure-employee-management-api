package io.github.biswajitsarkarsystems.employeeapi.repository.spec;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Employee;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class EmployeeSpecifications {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private EmployeeSpecifications() {
    }

    public static Specification<Employee> withFilters(
            String query,
            Long departmentId,
            EmploymentStatus status,
            BigDecimal minSalary,
            BigDecimal maxSalary,
            LocalDate hiredFrom,
            LocalDate hiredTo,
            boolean includeDeleted) {

        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (!includeDeleted) {
                predicates.add(cb.isNull(root.get("deletedAt")));
            }

            if (query != null && !query.isBlank()) {
                String escaped = escapeLikeWildcards(query.trim().toLowerCase(Locale.ROOT));
                String pattern = "%" + escaped + "%";
                Expression<String> fullName = cb.concat(
                        cb.concat(cb.lower(root.get("firstName")), " "),
                        cb.lower(root.get("lastName")));

                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), pattern, LIKE_ESCAPE_CHAR),
                        cb.like(cb.lower(root.get("lastName")), pattern, LIKE_ESCAPE_CHAR),
                        cb.like(fullName, pattern, LIKE_ESCAPE_CHAR),
                        cb.like(cb.lower(root.get("workEmail")), pattern, LIKE_ESCAPE_CHAR),
                        cb.like(cb.lower(root.get("employeeCode")), pattern, LIKE_ESCAPE_CHAR),
                        cb.like(cb.lower(root.get("jobTitle")), pattern, LIKE_ESCAPE_CHAR)
                ));
            }

            if (departmentId != null) {
                predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("employmentStatus"), status));
            }

            if (minSalary != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("salary"), minSalary));
            }

            if (maxSalary != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("salary"), maxSalary));
            }

            if (hiredFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("hireDate"), hiredFrom));
            }

            if (hiredTo != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("hireDate"), hiredTo));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String escapeLikeWildcards(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}