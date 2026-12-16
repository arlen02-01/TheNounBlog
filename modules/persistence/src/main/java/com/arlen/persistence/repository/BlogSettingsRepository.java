package com.arlen.persistence.repository;

import com.arlen.persistence.entity.BlogSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlogSettingsRepository extends JpaRepository<BlogSettings, Long> {
}
