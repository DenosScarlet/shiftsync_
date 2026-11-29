package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.RecurringRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurringRuleRepository extends JpaRepository<RecurringRule, Long> {
}
