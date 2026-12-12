package im.kagami.user.service;

import im.kagami.common.exception.BusinessException;
import im.kagami.common.exception.ErrorCode;
import im.kagami.user.domain.User;
import im.kagami.user.dto.UserMeResponse;
import im.kagami.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;

    public User getUser(String username) {
        return userMapper.getByUsername(username);
    }

    public void register(User user) {
        userMapper.insert(user);
    }

    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    public Map<Long, User> mapByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectByIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    /**
     * Profile of the authenticated user.
     *
     * @throws BusinessException {@code USER_NOT_FOUND} when the user no longer exists
     */
    public UserMeResponse getCurrentUser(String username) {
        return UserMeResponse.from(requireUser(username));
    }

    private User requireUser(String username) {
        User user = userMapper.getByUsername(username);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "No such user: " + username);
        }
        return user;
    }
}
