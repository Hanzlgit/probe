package com.sre.probe.worker.repository;

import com.sre.probe.worker.entity.ProbeResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProbeResultRepository extends JpaRepository<ProbeResult, String> {

    Page<ProbeResult> findByTargetIdOrderByCreatedAtDesc(String targetId, Pageable pageable);
}
