package com.stowa.FlareAPI.department;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, Integer> {

    @Override
    @EntityGraph(attributePaths = "head")
    List<Department> findAll();

    @Override
    @EntityGraph(attributePaths = "head")
    Optional<Department> findById(Integer id);
}
