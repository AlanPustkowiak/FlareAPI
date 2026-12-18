package com.stowa.FlareAPI.department;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public List<DepartmentResponse> findAll() {
        return departmentRepository.findAll().stream().map(DepartmentResponse::from).toList();
    }

    public DepartmentResponse findById(Integer id) {
        return DepartmentResponse.from(getById(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        var department = new Department();
        request.applyTo(department);
        return DepartmentResponse.from(departmentRepository.save(department));
    }

    @Transactional
    public DepartmentResponse update(Integer id, DepartmentRequest request) {
        var department = getById(id);
        request.applyTo(department);
        return DepartmentResponse.from(department);
    }

    @Transactional
    public void delete(Integer id) {
        departmentRepository.delete(getById(id));
    }

    public Department getById(Integer id) {
        return departmentRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Nie znaleziono departamentu"));
    }
}
