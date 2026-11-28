package br.com.vitorcarvalho.order_management_api.modules.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.vitorcarvalho.order_management_api.modules.exceptions.EmailAlreadyExistsException;
import br.com.vitorcarvalho.order_management_api.modules.exceptions.InvalidCredentialException;
import br.com.vitorcarvalho.order_management_api.modules.exceptions.UserNotFoundException;
import br.com.vitorcarvalho.order_management_api.modules.user.UserEntity;
import br.com.vitorcarvalho.order_management_api.modules.user.dto.CreateUserRequest;
import br.com.vitorcarvalho.order_management_api.modules.user.dto.DeleteUserRequest;
import br.com.vitorcarvalho.order_management_api.modules.user.dto.UserResponse;
import br.com.vitorcarvalho.order_management_api.modules.user.mappers.UserMapper;
import br.com.vitorcarvalho.order_management_api.modules.user.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {
    
    @InjectMocks
    private UserService userService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    //Create
    @Test
    void shouldThrowWhenEmailAlreadyExists(){
        CreateUserRequest dto = new CreateUserRequest();
        dto.setEmail("vitor@email.com");

        when(userRepository.existsByEmail(dto.getEmail())).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class, () -> userService.create(dto));
        verify(userMapper, never()).toEntity(any());
        verify(userMapper, never()).toResponse(any());
        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldCreateUser(){
        CreateUserRequest dto = new CreateUserRequest();
        dto.setEmail("vitor@email.com");
        dto.setPassword("senha");
        UserEntity user = new UserEntity();
        UserEntity savedUser = new UserEntity();
        UserResponse expectedResponse = new UserResponse();


        when(userRepository.existsByEmail(dto.getEmail())).thenReturn(false);
        when(userMapper.toEntity(dto)).thenReturn(user);
        when(passwordEncoder.encode(dto.getPassword())).thenReturn("senhaCriptografada");
        when(userRepository.save(user)).thenReturn(savedUser);
        when(userMapper.toResponse(savedUser)).thenReturn(expectedResponse);

        UserResponse result = userService.create(dto);

        assertEquals(expectedResponse, result);
        assertEquals("senhaCriptografada", user.getPassword());
        verify(passwordEncoder).encode(dto.getPassword());
        verify(userRepository).save(user);
        verify(userMapper).toResponse(savedUser);
    }

    //Delete
    @Test
    void shouldThrowWhenDeletingNonExistingUser(){
        DeleteUserRequest request = new DeleteUserRequest();
        UUID id = UUID.randomUUID();

        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.delete(id, request));
        verify(passwordEncoder, never()).matches(any(), any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldDeleteUser(){
        UUID id = UUID.randomUUID();
        UserEntity user = new UserEntity();
        DeleteUserRequest request = new DeleteUserRequest();
        user.setPassword("senhaCriptografada");
        request.setPassword("senha");

        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.getPassword(), user.getPassword())).thenReturn(true);

        userService.delete(id, request);

        assertFalse(user.isActive());
        verify(userRepository).save(user);
    }

    @Test
    void shouldThrowWhenPasswordIsIncorrect(){
        UUID id = UUID.randomUUID();
        UserEntity user = new UserEntity();
        DeleteUserRequest request = new DeleteUserRequest();
        user.setPassword("senhaCriptografada");
        request.setPassword("senhaIncorreta");

        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.getPassword(), user.getPassword())).thenReturn(false);

        assertThrows(InvalidCredentialException.class, () -> userService.delete(id, request));
        assertTrue(user.isActive());
        verify(userRepository).findById(id);
        verify(passwordEncoder).matches(request.getPassword(), user.getPassword());
        verify(userRepository, never()).save(any());
    }

    //findByFilter
    @Test
    void shouldFilterByActiveWhenOnlyActiveIsProvided(){
        UserEntity active = new UserEntity();
        UserEntity inactive = new UserEntity();
        active.setActive(true);
        inactive.setActive(false);

        when(userRepository.findAll()).thenReturn(List.<UserEntity>of(active, inactive));
        
        List<UserResponse> result = userService.findByFilter(null, true);

        assertEquals(1, result.size());
        verify(userMapper).toResponse(active);
        verify(userMapper, never()).toResponse(inactive);
    }

    @Test
    void shouldFilterByNameWhenOnlyNameIsProvided(){
        UserEntity user = new UserEntity();
        UserResponse response = new UserResponse();
        user.setName("Vitor");

        when(userRepository.findByNameContainingIgnoreCase("vitor")).thenReturn(List.<UserEntity>of(user));
        when(userMapper.toResponse(user)).thenReturn(response);

        List<UserResponse> result = userService.findByFilter("vitor", null);

        assertEquals(1, result.size());
        assertEquals(response, result.getFirst());
        verify(userMapper).toResponse(user);
        verify(userRepository, never()).findAll();
    }

    @Test
    void shouldFilterWhenNameAndActiveAreProvided(){
        UserEntity active = new UserEntity();
        UserEntity inactive = new UserEntity();
        active.setName("User");
        active.setActive(true);
        inactive.setName("User");
        inactive.setActive(false);

        when(userRepository.findByNameContainingIgnoreCase("user")).thenReturn(List.<UserEntity>of(active, inactive));

        List<UserResponse> result = userService.findByFilter("user", true);

        assertEquals(1, result.size());
        verify(userMapper).toResponse(active);
        verify(userRepository, never()).findAll();
        verify(userMapper, never()).toResponse(inactive);
    }

    @Test
    void shouldReturnAllUsersWhenNoFilterIsProvided(){
        UserEntity active = new UserEntity();
        UserEntity inactive = new UserEntity();
        active.setName("User");
        active.setActive(true);
        inactive.setName("User");
        inactive.setActive(false);

        when(userRepository.findAll()).thenReturn(List.<UserEntity>of(active, inactive));

        List<UserResponse> result = userService.findByFilter(null, null);

        assertEquals(2, result.size());
        verify(userRepository).findAll();
        verify(userMapper).toResponse(active);
        verify(userMapper).toResponse(inactive);
        verify(userRepository, never()).findByNameContainingIgnoreCase(any());
    }

    //findAll
    @Test
    void shouldFindAll(){
        UserEntity user = new UserEntity();
        UserResponse response = new UserResponse();
        
        when(userRepository.findAll()).thenReturn(List.<UserEntity>of(user));
        when(userMapper.toResponse(user)).thenReturn(response);

        List<UserResponse> result = userService.findAll();

        assertEquals(response, result.getFirst());
        assertEquals(1, result.size());
        verify(userRepository).findAll();
        verify(userMapper).toResponse(user);
    }
}
