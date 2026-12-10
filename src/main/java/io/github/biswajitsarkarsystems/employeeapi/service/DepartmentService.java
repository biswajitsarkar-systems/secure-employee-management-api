package io.github.biswajitsarkarsystems.employeeapi.service;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.Department;
import io.github.biswajitsarkarsystems.employeeapi.dto.common.PageResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.department.DepartmentCreateRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.department.DepartmentResponse;
import io.github.biswajitsarkarsystems.employeeapi.dto.department.DepartmentUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.exception.BadRequestException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ConflictException;
import io.github.biswajitsarkarsystems.employeeapi.exception.ResourceNotFoundException;
import io.github.biswajitsarkarsystems.employeeapi.repository.DepartmentRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.EmployeeRepository;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartmentService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "code", "name", "costCenter", "createdAt", "updatedAt");

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;

    public DepartmentService(
            DepartmentRepository departmentRepository,
            EmployeeRepository employeeRepository) {
        this.departmentRepository = departmentRepository;
        this.employeeRepository = employeeRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> listDepartments(int page, int size, String sortBy, String direction) {
        Pageable pageable = buildSafePageable(page, size, sortBy, direction);
        Page<DepartmentResponse> result = departmentRepository.findAll(pageable)
                .map(DepartmentResponse::fromEntity);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public DepartmentResponse getById(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));
        return DepartmentResponse.fromEntity(department);
    }

    @Transactional
    public DepartmentResponse create(DepartmentCreateRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        String name = request.name().trim();

        if (departmentRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Department code already exists: " + code);
        }
        if (departmentRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Department name already exists: " + name);
        }

        Department department = new Department(
                code,
                name,
                trimToNull(request.description()),
                trimToNull(request.costCenter()));

        Department saved = departmentRepository.saveAndFlush(department);
        return DepartmentResponse.fromEntity(saved);
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentUpdateRequest request) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));

        if (!Objects.equals(department.getVersion(), request.version())) {
            throw new ConflictException(
                    "Department was modified by another request. Current version is "
                            + department.getVersion() + ", but received " + request.version() + ".");
        }

        String code = request.code().trim().toUpperCase(Locale.ROOT);
        String name = request.name().trim();

        if (departmentRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("Department code already exists: " + code);
        }
        if (departmentRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Department name already exists: " + name);
        }

        department.setCode(code);
        department.setName(name);
        department.setDescription(trimToNull(request.description()));
        department.setCostCenter(trimToNull(request.costCenter()));

        Department saved = departmentRepository.saveAndFlush(department);
        return DepartmentResponse.fromEntity(saved);
    }

    @Transactional
    public void delete(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));

        long activeEmployees = employeeRepository.countByDepartmentIdAndDeletedAtIsNull(id);
        if (activeEmployees > 0) {
            throw new ConflictException(
                    "Cannot delete department '" + department.getCode() + "' because "
                            + activeEmployees + " active employee(s) are still assigned to it.");
        }

        departmentRepository.delete(department);
    }

    private Pageable buildSafePageable(int page, int size, String sortBy, String direction) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String safeSortField = (sortBy == null || sortBy.isBlank()) ? "id" : sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(safeSortField)) {
            throw new BadRequestException("Unsupported sort field for departments: " + safeSortField);
        }

        Sort.Direction sortDir;
        try {
            sortDir = Sort.Direction.fromString(
                    (direction == null || direction.isBlank()) ? "asc" : direction.trim());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported sort direction: " + direction + ". Use 'asc' or 'desc'.");
        }

        return PageRequest.of(safePage, safeSize, Sort.by(sortDir, safeSortField));
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}