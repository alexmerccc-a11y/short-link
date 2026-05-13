

package com.nageoffer.shortlink.admin.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nageoffer.shortlink.admin.common.convention.result.Result;
import com.nageoffer.shortlink.admin.remote.dto.req.ShortLinkRecycleBinPageReqDTO;
import com.nageoffer.shortlink.admin.remote.dto.resp.ShortLinkPageRespDTO;

/**
 * admin 模块回收站服务接口。
 *
 * <p>这里不是回收站状态修改的真实业务实现，而是管理端的查询编排：
 * 根据当前登录用户计算可访问的分组集合，再调用 project 模块查询回收站短链。</p>
 */
public interface RecycleBinService {

    /**
     * 分页查询当前用户可见的回收站短链接。
     *
     * <p>核心目标是防止用户通过构造 gidList 查询其他用户的回收站数据。</p>
     *
     * @param requestParam 请求参数
     * @return 返回参数包装
     */
    Result<Page<ShortLinkPageRespDTO>> pageRecycleBinShortLink(ShortLinkRecycleBinPageReqDTO requestParam);
}
