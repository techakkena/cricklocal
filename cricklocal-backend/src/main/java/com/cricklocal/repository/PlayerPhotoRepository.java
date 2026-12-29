package com.cricklocal.repository;

import com.cricklocal.entity.PlayerPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerPhotoRepository extends JpaRepository<PlayerPhoto, Long> {
}
