package com.eams.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.CourseLessonSaveDTO;
import com.eams.course.entity.EduCourseLesson;
import com.eams.course.mapper.CatalogCourseMapper;
import com.eams.course.mapper.EduCourseLessonMapper;
import com.eams.course.security.CourseContentAccess;
import com.eams.course.vo.CatalogLessonVO;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

@Service
public class CourseLessonService {
    private final EduCourseLessonMapper lessonMapper;
    private final CatalogCourseMapper catalog;
    private final CourseContentAccess contentAccess;
    private final CourseVideoStorage videoStorage;

    public CourseLessonService(EduCourseLessonMapper lessonMapper, CatalogCourseMapper catalog,
                               CourseContentAccess contentAccess, CourseVideoStorage videoStorage) {
        this.lessonMapper = lessonMapper;
        this.catalog = catalog;
        this.contentAccess = contentAccess;
        this.videoStorage = videoStorage;
    }

    @Transactional(readOnly = true)
    public List<EduCourseLesson> listLessons(Long courseId) {
        contentAccess.requireCourse(courseId);
        return lessonMapper.selectList(new LambdaQueryWrapper<EduCourseLesson>()
                .eq(EduCourseLesson::getCourseId, courseId)
                .orderByAsc(EduCourseLesson::getSortOrder, EduCourseLesson::getId));
    }

    @Transactional
    public Long addLesson(Long courseId, CourseLessonSaveDTO input) {
        // 与删除课程时锁定同一条课程记录，避免在删除过程中新增课节。
        contentAccess.lockOwnedCourse(courseId);

        EduCourseLesson lesson = new EduCourseLesson();
        lesson.setCourseId(courseId);
        lesson.setTitle(input.getTitle().strip());
        lesson.setSortOrder(input.getSortOrder());
        lesson.setPreviewEnabled(input.getPreviewEnabled());
        lessonMapper.insert(lesson);
        return lesson.getId();
    }

    @Transactional
    public void updateLesson(Long courseId, Long lessonId, CourseLessonSaveDTO input) {
        contentAccess.lockOwnedCourse(courseId);
        // 同时匹配课程和课节，保证操作的是当前课程的课节。
        int rows = lessonMapper.update(null, new LambdaUpdateWrapper<EduCourseLesson>()
                .eq(EduCourseLesson::getCourseId, courseId)
                .eq(EduCourseLesson::getId, lessonId)
                .set(EduCourseLesson::getTitle, input.getTitle().strip())
                .set(EduCourseLesson::getSortOrder, input.getSortOrder())
                .set(EduCourseLesson::getPreviewEnabled, input.getPreviewEnabled()));
        // 有的数据源只统计发生变化的行。重复保存相同内容也算成功。
        if (rows == 0 && !lessonMapper.exists(lessonInCourse(courseId, lessonId))) {
            throw new BizException(ResultCode.NOT_FOUND, "当前课程下没有该课节");
        }
    }

    @Transactional
    public void deleteLesson(Long courseId, Long lessonId) {
        EduCourseLesson lesson = lockLesson(courseId, lessonId);
        if (lessonMapper.deleteById(lessonId) != 1) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "课节删除失败，请稍后重试");
        }
        cleanUpVideoAfterTransaction(lesson.getVideoKey(), null);
    }

    @Transactional
    public void uploadVideo(Long courseId, Long lessonId, MultipartFile file) {
        EduCourseLesson lesson = lockLesson(courseId, lessonId);
        String newKey = videoStorage.save(file);
        cleanUpVideoAfterTransaction(lesson.getVideoKey(), newKey);
        int updated = lessonMapper.update(null, new LambdaUpdateWrapper<EduCourseLesson>()
                .eq(EduCourseLesson::getId, lessonId)
                .set(EduCourseLesson::getVideoKey, newKey));
        if (updated != 1) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "视频关联失败，请稍后重试");
        }
    }

    @Transactional(readOnly = true)
    public List<CatalogLessonVO> listCatalogLessons(Long courseId) {
        if (!catalog.isPublic(courseId)) {
            throw new BizException(ResultCode.NOT_FOUND, "课程未公开或已下架");
        }
        return catalogOutline(courseId);
    }

    // 详页已在同一事务中校验公开状态，可直接读取目录。
    List<CatalogLessonVO> catalogOutline(Long courseId) {
        return lessonMapper.selectList(new LambdaQueryWrapper<EduCourseLesson>()
                        .select(EduCourseLesson::getId, EduCourseLesson::getTitle, EduCourseLesson::getSortOrder,
                                EduCourseLesson::getPreviewEnabled, EduCourseLesson::getVideoKey)
                        .eq(EduCourseLesson::getCourseId, courseId)
                        .orderByAsc(EduCourseLesson::getSortOrder, EduCourseLesson::getId))
                .stream()
                .map(lesson -> new CatalogLessonVO(lesson.getId(), lesson.getTitle(), lesson.getSortOrder(),
                        Boolean.TRUE.equals(lesson.getPreviewEnabled()) && lesson.isVideoUploaded()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<Resource> findPreviewVideo(Long courseId, Long lessonId) {
        return catalog.isPublic(courseId) ? findLessonVideo(courseId, lessonId, true) : Optional.empty();
    }

    @Transactional(readOnly = true)
    public Resource ownerPreview(Long courseId, Long lessonId) {
        contentAccess.requireOwnedCourse(courseId);
        return requireVideo(courseId, lessonId);
    }

    // 供已完成权限校验的学员播放与作者预览共用。
    Resource requireVideo(Long courseId, Long lessonId) {
        return findLessonVideo(courseId, lessonId, false)
                .orElseThrow(() -> new BizException(ResultCode.NOT_FOUND, "课节视频不可用"));
    }

    private Optional<Resource> findLessonVideo(Long courseId, Long lessonId, boolean previewOnly) {
        EduCourseLesson lesson = lessonMapper.selectOne(lessonInCourse(courseId, lessonId)
                .select(EduCourseLesson::getVideoKey)
                .eq(previewOnly, EduCourseLesson::getPreviewEnabled, true));
        return lesson == null ? Optional.empty() : videoStorage.find(lesson.getVideoKey());
    }

    // 更换视频和删除课节使用同一把锁，防止同时操作时误删仍在使用的视频。
    private EduCourseLesson lockLesson(Long courseId, Long lessonId) {
        contentAccess.lockOwnedCourse(courseId);
        EduCourseLesson lesson = lessonMapper.selectOne(lessonInCourse(courseId, lessonId)
                .select(EduCourseLesson::getId, EduCourseLesson::getVideoKey)
                .last("FOR UPDATE"));
        if (lesson == null) {
            throw new BizException(ResultCode.NOT_FOUND, "当前课程下没有该课节");
        }
        return lesson;
    }

    private void cleanUpVideoAfterTransaction(String oldKey, String newKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // 提交成功后清理旧文件，回滚时只清理本次上传的文件。
                if (status == STATUS_COMMITTED) {
                    videoStorage.delete(oldKey);
                } else if (status == STATUS_ROLLED_BACK) {
                    videoStorage.delete(newKey);
                }
            }
        });
    }

    private LambdaQueryWrapper<EduCourseLesson> lessonInCourse(Long courseId, Long lessonId) {
        return new LambdaQueryWrapper<EduCourseLesson>()
                .eq(EduCourseLesson::getCourseId, courseId)
                .eq(EduCourseLesson::getId, lessonId);
    }
}
