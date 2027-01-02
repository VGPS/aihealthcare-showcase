package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data repository for {@link VendorPageChangeEntity} (VC-1).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
public interface VendorPageChangeRepository extends JpaRepository<VendorPageChangeEntity, String> {

    /** Newest changes first; the page size in {@code pageable} is the limit. */
    List<VendorPageChangeEntity> findAllByOrderByDetectedAtDesc(Pageable pageable);

    java.util.Optional<VendorPageChangeEntity> findFirstByPageUrlOrderByDetectedAtDesc(String pageUrl);

    boolean existsByArchiveUrl(String archiveUrl);
}
