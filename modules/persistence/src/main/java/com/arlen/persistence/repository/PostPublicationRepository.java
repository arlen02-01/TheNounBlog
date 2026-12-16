package com.arlen.persistence.repository;

import com.arlen.persistence.entity.PostPublication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostPublicationRepository extends JpaRepository<PostPublication, Long> {
    Optional<PostPublication> findByPostId(Long postId);
}
