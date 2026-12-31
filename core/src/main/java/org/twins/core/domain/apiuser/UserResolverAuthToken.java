package org.twins.core.domain.apiuser;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.HttpRequestService;

import java.util.UUID;

@Component
@RequestScope
@RequiredArgsConstructor
public class UserResolverAuthToken implements UserResolver {
    final HttpRequestService httpRequestService;

    @Value("${twins.dev-mode.enabled:false}")
    private boolean devModeEnabled;

    @Override
    public UUID resolveCurrentUserId() throws ServiceException {
        String authToken = httpRequestService.getAuthTokenFromRequest();
        //todo fixme with crypt
        String[] tokenData = authToken.split(",");
        UUID userId = UUID.fromString(tokenData[0].trim());
        if (!devModeEnabled && SystemIds.User.ALL_SYSTEM_USERS_SET.contains(userId))
            throw new ServiceException(ErrorCodeCommon.FORBIDDEN, "system user[" + userId + "] can not authenticate via AuthToken header");
        return userId;
    }
}
