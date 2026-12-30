package com.arlen.persistence.repository;

import com.arlen.persistence.entity.BlockDefinition;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Set;

public interface BlockDefinitionRepository extends Repository<BlockDefinition, Long> {
    List<BlockDefinition> findAllByActiveTrueOrderBySortOrderAscCodeAsc();
    List<BlockDefinition> findAllByCodeIn(Set<String> codes);
}
