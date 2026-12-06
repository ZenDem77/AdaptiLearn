package com.csit321g4.zenzone.adaptilearn.repository;

import com.csit321g4.zenzone.adaptilearn.entity.AdaptiveRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdaptiveRuleRepository extends JpaRepository<AdaptiveRule, Long> {

    List<AdaptiveRule> findByOwnerIdOrderById(Long ownerId);

    Optional<AdaptiveRule> findByIdAndOwnerId(Long id, Long ownerId);
}
