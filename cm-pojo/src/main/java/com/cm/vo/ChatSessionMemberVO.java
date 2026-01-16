package com.cm.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * @author 31373
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ChatSessionMemberVO implements Serializable {

    /**
     * 发送者昵称
     */
    private String nickname;

    /**
     * 头像
     */
    private String avatar;

}
