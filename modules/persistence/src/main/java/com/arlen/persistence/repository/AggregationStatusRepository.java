package com.arlen.persistence.repository;

import com.arlen.persistence.entity.AggregationStatus;
import com.arlen.persistence.enums.AggregationType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AggregationStatusRepository extends JpaRepository<AggregationStatus, AggregationType> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AggregationStatus a where a.aggregationType = :aggregationType")
    Optional<AggregationStatus> findByIdForUpdate(@Param("aggregationType") AggregationType aggregationType);
}
