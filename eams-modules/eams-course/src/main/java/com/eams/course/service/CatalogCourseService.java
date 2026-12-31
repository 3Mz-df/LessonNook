package com.eams.course.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eams.common.api.PageResult;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.mapper.CatalogCourseMapper;
import com.eams.course.mapper.CreatorProfileMapper;
import com.eams.course.vo.CatalogCourseVO;
import com.eams.course.vo.CatalogLessonVO;
import com.eams.course.vo.CreatorProfileVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CatalogCourseService {
    private static final int PAGE_SIZE = 12;
    private final CatalogCourseMapper courseMapper;
    private final CreatorProfileMapper profileMapper;
    private final CourseLessonService lessonService;

    public CatalogCourseService(CatalogCourseMapper courseMapper, CreatorProfileMapper profileMapper,
                                CourseLessonService lessonService) {
        this.courseMapper = courseMapper;
        this.profileMapper = profileMapper;
        this.lessonService = lessonService;
    }

    public PageResult<CatalogCourseVO> listCourses(int pageNum) {
        Page<CatalogCourseVO> page = new Page<>(pageNum, PAGE_SIZE);
        page.setCountId("countPublicCourses");
        return pageResult(page, courseMapper.listPublicCourses(page));
    }

    @Transactional(readOnly = true)
    public CourseDetail courseDetail(Long courseId) {
        CatalogCourseVO course = courseMapper.findPublicCourse(courseId);
        if (course == null) throw new BizException(ResultCode.NOT_FOUND, "课程未公开或已下架");
        CreatorProfileVO creator = course.creatorId() == null ? null : profileMapper.findActiveCreator(course.creatorId());
        return new CourseDetail(course, creator, lessonService.catalogOutline(courseId));
    }

    @Transactional(readOnly = true)
    public CreatorPage creatorPage(Long creatorId, int pageNum) {
        CreatorProfileVO creator = profileMapper.findActiveCreator(creatorId);
        if (creator == null) throw new BizException(ResultCode.NOT_FOUND, "创作者主页不可用");
        Page<CatalogCourseVO> page = new Page<>(pageNum, PAGE_SIZE);
        page.setCountId("countCreatorCourses");
        return new CreatorPage(creator, pageResult(page, courseMapper.listCreatorCourses(page, creatorId)));
    }

    private PageResult<CatalogCourseVO> pageResult(Page<CatalogCourseVO> page, List<CatalogCourseVO> courses) {
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), courses);
    }

    public record CourseDetail(CatalogCourseVO course, CreatorProfileVO creator, List<CatalogLessonVO> lessons) {
    }

    public record CreatorPage(CreatorProfileVO creator, PageResult<CatalogCourseVO> courses) {
    }
}
