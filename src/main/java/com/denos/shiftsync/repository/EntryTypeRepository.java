package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.EntryType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntryTypeRepository extends JpaRepository<EntryType, Long> {
}
