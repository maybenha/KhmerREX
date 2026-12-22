package com.khmerrex.repository;
import com.khmerrex.entity.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {}