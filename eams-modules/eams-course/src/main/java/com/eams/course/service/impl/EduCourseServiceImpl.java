package com.eams.course.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eams.common.api.PageResult;
import com.eams.common.context.UserContext;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import com.eams.course.dto.CourseAddDTO;
import com.eams.course.dto.CourseQueryDTO;
import com.eams.course.dto.CourseUpdateDTO;
import com.eams.course.entity.EduCourse;
import com.eams.course.entity.EduCourseLesson;
import com.eams.course.entity.EduPackageCourse;
import com.eams.course.enums.CourseStatus;
import com.eams.course.mapper.EduCourseLessonMapper;
import com.eams.course.mapper.EduCourseMapper;
import com.eams.course.mapper.EduPackageCourseMapper;
import com.eams.course.security.CourseContentAccess;
import com.eams.course.service.EduCourseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 课程业务实现
 */
@Service
public class EduCourseServiceImpl
        extends ServiceImpl<EduCourseMapper, EduCourse>
        implements EduCourseService{

    private final EduPackageCourseMapper eduPackageCourseMapper;
    private final EduCourseLessonMapper eduCourseLessonMapper;

    private final CourseContentAccess contentAccess;

    public EduCourseServiceImpl(EduPackageCourseMapper eduPackageCourseMapper,
                                EduCourseLessonMapper eduCourseLessonMapper,
                                CourseContentAccess contentAccess) {
        this.eduPackageCourseMapper = eduPackageCourseMapper;
        this.eduCourseLessonMapper = eduCourseLessonMapper;
        this.contentAccess = contentAccess;
    }

    /**
     * 添加课程
     * @param courseAddDTO
     * @return
     */
    @Override
    public Long addCourse(CourseAddDTO courseAddDTO) {
        EduCourse course = new EduCourse();
        course.setOwnerUserId(contentAccess.ownerForNewContent());
        course.setCourseName(courseAddDTO.getCourseName().strip());
        course.setDescription(courseAddDTO.getDescription());
        course.setAudience(stripOptional(courseAddDTO.getAudience()));
        course.setLearningObjectives(stripOptional(courseAddDTO.getLearningObjectives()));
        course.setStatus(CourseStatus.DRAFT.getCode());
        if (!save(course)) throw new BizException("课程添加失败，请稍后重试");
        return course.getId();
    }

    /**
     * 查询获取课程详情
     * @param id
     * @return
     */
    @Override
    public EduCourse getCourseDetail(Long id){
        return contentAccess.requireCourse(id);
    }

    @Override
    public List<EduCourse> listCourses() {
        return this.list(contentAccess.visibleCourses());
    }

    /**
     * 分页查询课程
     * @param queryDTO
     * @return
     */
    @Override
    public PageResult<EduCourse> pageQuery(CourseQueryDTO queryDTO){
        //创建分页对象 设置页码和每页条数
        Page<EduCourse> page1 = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());

        //创建查询条件清单
        LambdaQueryWrapper<EduCourse> wrapper = contentAccess.visibleCourses();
        //传入关键词时根据课程名称模糊查询
        String keyword = queryDTO.getKeyword();
        if(keyword != null && !keyword.isBlank()){
            wrapper.like(EduCourse::getCourseName, keyword.trim());
        }
        //传入状态时按状态精确筛选
        if (queryDTO.getStatus() != null){
            wrapper.eq(EduCourse::getStatus, queryDTO.getStatus());
        }
        //按课程id倒叙排列（新课程在前面）
        wrapper.orderByDesc(EduCourse::getId);

        //执行分页查询
        this.page(page1, wrapper);

        return PageResult.of(
                page1.getCurrent(),
                page1.getSize(),
                page1.getTotal(),
                page1.getRecords()
        );
    }

    /**
     * 修改课程
     * @param courseUpdateDTO
     */
    @Override
    @Transactional
    public void updateCourse(CourseUpdateDTO courseUpdateDTO){
        contentAccess.lockOwnedCourse(courseUpdateDTO.getId());

        String description = Objects.requireNonNullElse(courseUpdateDTO.getDescription(), "");
        String audience = stripOptional(courseUpdateDTO.getAudience());
        String objectives = stripOptional(courseUpdateDTO.getLearningObjectives());

        //指定要修改的记录 要更新的字段
        LambdaUpdateWrapper<EduCourse> wrapper = new LambdaUpdateWrapper<>();

        wrapper.eq(EduCourse::getId, courseUpdateDTO.getId())
                .set(EduCourse::getCourseName, courseUpdateDTO.getCourseName().trim())
                .set(EduCourse::getDescription, description)
                .set(audience != null, EduCourse::getAudience, audience)
                .set(objectives != null, EduCourse::getLearningObjectives, objectives)
                .set(EduCourse::getUpdateTime, LocalDateTime.now());

        //执行修改
        boolean updated = this.update(wrapper);
        if(!updated){
            throw new BizException("课程修改失败，请刷新后重试");
        }
    }

    private String stripOptional(String value) {
        return value == null ? null : value.strip();
    }

    /**
     * 课程状态（上架）
     * @param id
     */
    @Override
    @Transactional
    public void publishedCourse(Long id){
        EduCourse course = contentAccess.lockOwnedCourse(id);
        if (course.getModerationReason() != null) {
            throw new BizException(ResultCode.FORBIDDEN, "课程已被平台下架，请等待管理员解除发布限制");
        }
        Integer currentStatus = course.getStatus();

        //检查是否有值
        if (currentStatus == null){
            throw new BizException("课程状态异常，无法上架");
        }

        //不允许重复上架
        if (currentStatus == CourseStatus.PUBLISHED.getCode()){
            throw new BizException("课程已上架，请勿重复操作");
        }

        //限定只有草稿或下架课程才能上架
        if (currentStatus != CourseStatus.DRAFT.getCode() && currentStatus != CourseStatus.OFF_SHELF.getCode()){
            throw new BizException("当前课程状态不允许上架");
        }

        //指定要更新的课程，并设置上架状态和修改时间
        LambdaUpdateWrapper<EduCourse> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EduCourse::getId,id)
                .eq(EduCourse::getStatus,currentStatus)
                .set(EduCourse::getStatus,CourseStatus.PUBLISHED.getCode())
                .set(EduCourse::getUpdateTime,LocalDateTime.now());

        //执行数据库更新
        boolean updated = this.update(wrapper);
        if (!updated){
            throw new BizException("课程上架失败，请刷新后重试");
        }
    }

    @Override
    @Transactional
    public void offShelfCourse(Long id, String reason) {
        EduCourse course = contentAccess.lockCourse(id);
        boolean admin = UserContext.requireLogin().getPlatformRole() == PlatformRole.ADMIN;
        Integer status = course.getStatus();
        if (course.getModerationReason() != null) {
            throw new BizException("课程已被平台下架，请勿重复操作");
        }
        if (status == null) {
            throw new BizException("课程状态异常，无法下架");
        }
        if (!admin && status == CourseStatus.OFF_SHELF.getCode()) {
            throw new BizException("课程已下架，请勿重复操作");
        }
        if (status != CourseStatus.PUBLISHED.getCode() && status != CourseStatus.OFF_SHELF.getCode()) {
            throw new BizException("当前课程状态不允许下架");
        }
        if (admin && (reason == null || reason.isBlank())) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "请填写下架原因");
        }

        // 和上架、解除限制使用同一条课程行锁：下架状态与限制原因一起提交。
        LambdaUpdateWrapper<EduCourse> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EduCourse::getId, id)
                .eq(EduCourse::getStatus, status)
                .set(EduCourse::getStatus, CourseStatus.OFF_SHELF.getCode())
                .set(EduCourse::getUpdateTime, LocalDateTime.now());
        if (admin) {
            wrapper.set(EduCourse::getModerationReason, reason.strip());
        }
        if (!this.update(wrapper)) {
            throw new BizException("课程下架失败，请刷新后重试");
        }
    }

    @Override
    @Transactional
    public void releaseModeration(Long id) {
        UserContext.requirePlatformAdmin();
        EduCourse course = contentAccess.lockCourse(id);
        if (course.getModerationReason() == null) {
            throw new BizException("课程没有待解除的发布限制");
        }

        // 只清除限制标记；管理员解除限制不会替作者上架。
        LambdaUpdateWrapper<EduCourse> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(EduCourse::getId, id)
                .eq(EduCourse::getStatus, CourseStatus.OFF_SHELF.getCode())
                .set(EduCourse::getModerationReason, null)
                .set(EduCourse::getUpdateTime, LocalDateTime.now());
        if (!this.update(wrapper)) {
            throw new BizException("解除发布限制失败，请刷新后重试");
        }
    }

    /**
     * 删除课程
     * @param id
     */
    @Override
    @Transactional
    public void deleteCourse(Long id) {
        // 先锁住课程。并发新增关联时，外键检查也需要访问这条记录。
        EduCourse course = contentAccess.lockOwnedCourse(id);
        if (course.getModerationReason() != null) {
            throw new BizException(ResultCode.FORBIDDEN, "平台下架的课程需先解除限制才能删除");
        }
        Integer currentStatus = course.getStatus();

        //检查课程状态
        if (currentStatus == null){
            throw new BizException("课程状态异常，无法删除");
        }
        //删除上架课程时抛异常提醒下架
        if (currentStatus == CourseStatus.PUBLISHED.getCode()){
            throw new BizException("请先下架课程再进行删除操作");
        }
        //只允许删除下架课程和草稿
        if(currentStatus != CourseStatus.OFF_SHELF.getCode() && currentStatus != CourseStatus.DRAFT.getCode()){
            throw new BizException("当前课程状态不允许删除");
        }
        // 只要还有一个套餐引用这门课程，就提示先解除关联。
        boolean referenced = eduPackageCourseMapper.exists(new LambdaQueryWrapper<EduPackageCourse>()
                .eq(EduPackageCourse::getCourseId, id));
        if (referenced) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "课程已被套餐引用，请先解除关联再删除");
        }

        // 保留课节内容，课程下还有课节时拒绝删除。
        if (eduCourseLessonMapper.exists(new LambdaQueryWrapper<EduCourseLesson>()
                .eq(EduCourseLesson::getCourseId, id))) {
            throw new BizException(ResultCode.VALIDATE_FAILED, "课程下还有课节，请先移除课节");
        }

        // 按课程 ID 和已检查的状态删除。
        LambdaQueryWrapper<EduCourse> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EduCourse::getId, id)
                .eq(EduCourse::getStatus, currentStatus);
        //执行删除
        boolean deleted = this.remove(wrapper);
        if (!deleted){
            throw new BizException("课程删除失败，请刷新后重试");
        }
    }
}
