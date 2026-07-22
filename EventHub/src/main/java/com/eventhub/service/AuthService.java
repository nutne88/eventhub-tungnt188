package com.eventhub.service;

import com.eventhub.dto.auth.LoginRequest;
import com.eventhub.dto.auth.LoginResponse;
import com.eventhub.dto.auth.RegisterRequest;
import com.eventhub.dto.auth.RegisterResponse;

public interface AuthService {

    /** Creates a UserAccount (role always PARTICIPANT) and its linked Participant in one transaction. */
    RegisterResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);
}
