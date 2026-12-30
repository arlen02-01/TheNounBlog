package com.arlen.persistence.entity;

import com.arlen.persistence.enums.AggregationType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "aggregation_status")
public class AggregationStatus {
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "aggregation_type", nullable = false, length = 50)
    private AggregationType aggregationType;

    @Column(name = "last_aggregation_date")
    private LocalDate lastAggregationDate;
}
