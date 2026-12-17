package com.settleflow.repository;

import com.settleflow.entity.ExpenseGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, Long> {
    List<ExpenseGroup> findByMembersIdOrderByCreatedAtDesc(Long userId);
}
