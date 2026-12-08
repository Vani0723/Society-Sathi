package com.societystaff.repository;

import com.societystaff.model.Notice;
import com.societystaff.model.NoticeAudience;
import com.societystaff.model.Society;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    List<Notice> findTop100BySocietyOrderByPinnedDescCreatedAtDesc(Society society);

    List<Notice> findTop100BySocietyAndAudienceOrderByPinnedDescCreatedAtDesc(Society society, NoticeAudience audience);
}
