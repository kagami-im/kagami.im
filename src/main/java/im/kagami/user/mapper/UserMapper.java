package im.kagami.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import im.kagami.user.domain.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    User getByUsername(@Param("username") String username);
}
