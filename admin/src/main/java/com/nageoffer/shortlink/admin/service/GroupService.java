

package com.nageoffer.shortlink.admin.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.nageoffer.shortlink.admin.dao.entity.GroupDO;
import com.nageoffer.shortlink.admin.dto.req.ShortLinkGroupSortReqDTO;
import com.nageoffer.shortlink.admin.dto.req.ShortLinkGroupUpdateReqDTO;
import com.nageoffer.shortlink.admin.dto.resp.ShortLinkGroupRespDTO;

import java.util.List;

/**
 * 短链接分组领域服务接口。
 *
 * <p>分组模块属于 admin 域，但它和 project 域有强关系：分组本身在 admin 表中维护，
 * 分组下的短链数量、短链分页、统计数据则来自 project 模块。</p>
 */
public interface GroupService extends IService<GroupDO> {

    /**
     * 给当前登录用户新增短链接分组。
     *
     * <p>当前登录用户来自 UserContext，适合用户主动在管理端创建分组。</p>
     *
     * @param groupName 短链接分组名
     */
    void saveGroup(String groupName);

    /**
     * 给指定用户新增短链接分组。
     *
     * <p>这个重载方法用于用户注册成功后创建默认分组，此时 UserContext 可能还不存在。</p>
     *
     * @param username  用户名
     * @param groupName 短链接分组名
     */
    void saveGroup(String username, String groupName);

    /**
     * 查询当前用户短链接分组集合。
     *
     * <p>实现层会通过远程调用补充每个分组下的短链数量。</p>
     *
     * @return 用户短链接分组集合
     */
    List<ShortLinkGroupRespDTO> listGroup();

    /**
     * 修改短链接分组。
     *
     * <p>按 username + gid 更新，保证用户只能操作自己的分组。</p>
     *
     * @param requestParam 修改链接分组参数
     */
    void updateGroup(ShortLinkGroupUpdateReqDTO requestParam);

    /**
     * 删除短链接分组。
     *
     * <p>使用逻辑删除，不直接物理删除。</p>
     *
     * @param gid 短链接分组标识
     */
    void deleteGroup(String gid);

    /**
     * 短链接分组排序。
     *
     * <p>批量更新 sortOrder，列表查询时按 sortOrder 和更新时间倒序排序。</p>
     *
     * @param requestParam 短链接分组排序参数
     */
    void sortGroup(List<ShortLinkGroupSortReqDTO> requestParam);
}
