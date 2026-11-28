package com.hsp.system.dto;

import lombok.Data;

/** 修改个人资料请求 */
@Data
public class ProfileRequest {

    private String phone;
    private String email;
    private String avatar;
}
