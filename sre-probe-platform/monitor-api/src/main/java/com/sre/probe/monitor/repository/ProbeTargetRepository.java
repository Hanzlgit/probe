package com.sre.probe.monitor.repository;

import com.sre.probe.monitor.entity.ProbeTarget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProbeTargetRepository extends JpaRepository<ProbeTarget, String> {
}
