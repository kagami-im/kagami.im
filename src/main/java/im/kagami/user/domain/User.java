package im.kagami.user.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@TableName("users")
@Data
public class User {

    public static final int STATUS_ACTIVE = 0;
    public static final int STATUS_BANNED = 1;

    /** Database-assigned (bigserial); see Post.id for why not snowflake. */
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String nickname;
    /** BCrypt digest; must never be exposed in API responses. */
    private String passwordHash;
    private String email;
    private String avatarUrl;
    private String bio;
    private Integer status;
    @TableField(fill = FieldFill.INSERT)
    private OffsetDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private OffsetDateTime updatedAt;
}
