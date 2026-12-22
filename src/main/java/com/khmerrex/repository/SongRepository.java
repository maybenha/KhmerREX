package com.khmerrex.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.Song;

public interface SongRepository extends JpaRepository<Song, Long> {
    List<Song> findByActiveTrueOrderByDisplayOrderAscCreatedAtDesc();
    List<Song> findAllByOrderByDisplayOrderAscCreatedAtDesc();
}