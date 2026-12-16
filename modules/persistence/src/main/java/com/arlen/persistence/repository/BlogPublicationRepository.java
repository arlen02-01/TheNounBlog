package com.arlen.persistence.repository;

import com.arlen.persistence.entity.BlogPublication;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlogPublicationRepository extends JpaRepository<BlogPublication, Long> {

}
