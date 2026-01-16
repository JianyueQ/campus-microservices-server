package com.cm.LLMTools;

import com.cm.constant.MapConstant;
import com.cm.constant.RedisConstant;
import com.cm.entity.Announcement;
import com.cm.service.AnnouncementService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * @author 31373
 */
@Slf4j
@Component
public class CampusTools {
    private final AnnouncementService announcementService;
    private final RedisTemplate<String, String> redisTemplate;

    public CampusTools(AnnouncementService announcementService, RedisTemplate<String, String> redisTemplate) {
        this.announcementService = announcementService;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 添加校园公告
     *
     * @param title            公告标题
     * @param content          公告内容
     * @param announcementType 公告类型（1:系统公告, 2:课程公告, 3:学校通知）
     * @param priority         优先级（1:一般, 2:重要, 3:紧急）
     * @param currentUserInfo  当前用户信息
     * @return 操作结果
     */
    public String addCampusAnnouncement(String title, String content, Integer announcementType, Integer priority, String startTime, String endTime ,Map<Object, Object> currentUserInfo) {
        try {
            String valueOf = String.valueOf(currentUserInfo.get(MapConstant.ID));
            long currentId;
            if ("null".equals(valueOf)) {
                currentId = -1L;
            } else {
                currentId = Long.parseLong(valueOf);
            }
            Announcement announcement = new Announcement();
            announcement.setTitle(title);
            announcement.setContent(content);
            announcement.setAnnouncementType(announcementType);
            announcement.setPriority(priority);
            announcement.setStatus(1);
            Map<Object, Object> map = redisTemplate.opsForHash().entries(RedisConstant.JWT_ID_KEY + currentId);
            String realName = map.get(MapConstant.REAL_NAME).toString();
            announcement.setPublisherId(currentId);
            announcement.setPublisherName(realName);
            announcement.setPublishTime(LocalDateTime.now());
            announcement.setCreateTime(LocalDateTime.now());
            announcement.setUpdateTime(LocalDateTime.now());
            announcement.setCreateUser(currentId);
            announcement.setUpdateUser(currentId);
            if (startTime != null && !startTime.isEmpty()){
                announcement.setStartTime(LocalDateTime.parse(startTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            }
            if (endTime != null && !endTime.isEmpty()){
                announcement.setEndTime(LocalDateTime.parse(endTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            }
                announcementService.addAnnouncementWithAiAgent(announcement);
            return "公告添加成功！标题：" + title;
        } catch (Exception e) {
            log.error("添加公告异常", e);
            throw new RuntimeException("添加公告异常");
        }
    }

    public static class SafeCampusTools {
        private final CampusTools campusTools;
        private final Map<Object, Object> currentUserInfo;

        public SafeCampusTools(CampusTools campusTools, Map<Object, Object> currentUserInfo) {
            this.campusTools = campusTools;
            this.currentUserInfo = currentUserInfo;
        }

        @Tool(description = "参数包括标题、内容、公告类型(1:系统公告,2:课程公告,3:学校通知)、优先级(1:一般,2:重要,3:紧急),可以根据需要添加生效开始的时间和生效结束时间")
        public String addAnnouncement(String title, String content, Integer announcementType, Integer priority, String startTime, String endTime) {
            return campusTools.addCampusAnnouncement(title, content, announcementType, priority, startTime, endTime, currentUserInfo);
        }
    }
}
