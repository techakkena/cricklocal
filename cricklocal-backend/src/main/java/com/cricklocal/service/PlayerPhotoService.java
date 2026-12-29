package com.cricklocal.service;

import com.cricklocal.entity.Player;
import com.cricklocal.entity.PlayerPhoto;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.PlayerPhotoRepository;
import com.cricklocal.repository.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

@Service
public class PlayerPhotoService {

    private static final long MAX_PHOTO_BYTES = 5L * 1024L * 1024L;

    private final PlayerRepository playerRepository;
    private final PlayerPhotoRepository playerPhotoRepository;

    public PlayerPhotoService(
            PlayerRepository playerRepository,
            PlayerPhotoRepository playerPhotoRepository) {
        this.playerRepository = playerRepository;
        this.playerPhotoRepository = playerPhotoRepository;
    }

    @Transactional
    public void upload(Long playerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose a player photo to upload.");
        }
        if (file.getSize() > MAX_PHOTO_BYTES) {
            throw new IllegalArgumentException("Player photos must be 5 MB or smaller.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Unable to read the uploaded photo.", exception);
        }

        String contentType = detectImageType(bytes);
        if (contentType == null) {
            throw new IllegalArgumentException("Only valid JPEG and PNG image files are supported.");
        }

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + playerId));

        PlayerPhoto photo = playerPhotoRepository.findById(playerId)
                .orElseGet(PlayerPhoto::new);
        photo.setPlayer(player);
        photo.setContentType(contentType);
        photo.setImageData(bytes);
        playerPhotoRepository.save(photo);
    }

    @Transactional(readOnly = true)
    public Optional<PhotoContent> getPhoto(Long playerId) {
        return playerPhotoRepository.findById(playerId)
                .map(photo -> new PhotoContent(photo.getContentType(), photo.getImageData()));
    }

    private String detectImageType(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return "image/png";
        }
        return null;
    }

    public record PhotoContent(String contentType, byte[] imageData) {}
}
