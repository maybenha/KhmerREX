package com.khmerrex.repository;

import com.khmerrex.entity.Advertisement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AdvertisementRepository extends JpaRepository<Advertisement, Long> {
    List<Advertisement> findByActiveTrueOrderByDisplayOrderAscCreatedAtDesc();
    List<Advertisement> findAllByOrderByDisplayOrderAscCreatedAtDesc();
}