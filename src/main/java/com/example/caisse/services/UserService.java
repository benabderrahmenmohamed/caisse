package com.example.caisse.services;

import com.example.caisse.models.Role;
import com.example.caisse.models.User;
import com.example.caisse.repository.CashSessionRepository;
import com.example.caisse.repository.RefreshTokenRepository;
import com.example.caisse.repository.RoleRepository;
import com.example.caisse.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private CashSessionRepository cashSessionRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder encoder;

    public User create(User user) {
        if (userRepository.existsByUsername(user.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken: " + user.getUsername());
        }
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use: " + user.getEmail());
        }
        user.setId(null);
        user.setPassword(encode(user.getPassword()));
        user.setRoles(findRoles(user));
        return userRepository.save(user);
    }

    public List<User> getAll() {
        return userRepository.findAll();
    }

    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + id));
    }

    public User getByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + username));
    }

    public User update(Long id, User newData) {
        User user = getById(id);
        if (userRepository.existsByUsernameAndIdNot(newData.getUsername(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken: " + newData.getUsername());
        }
        if (userRepository.existsByEmailAndIdNot(newData.getEmail(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use: " + newData.getEmail());
        }
        user.setUsername(newData.getUsername());
        user.setEmail(newData.getEmail());
        user.setPassword(encode(newData.getPassword()));
        user.setRoles(findRoles(newData));
        return userRepository.save(user);
    }

    // @Transactional: the refresh token and the user are deleted together, or not at all
    @Transactional
    public void delete(Long id) {
        User user = getById(id);
        // We keep the users of the old cash sessions
        if (cashSessionRepository.existsByUserId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This user has cash sessions: " + id);
        }
        refreshTokenRepository.findByUserId(id).ifPresent(token -> refreshTokenRepository.delete(token));
        userRepository.delete(user);
    }

    // We never save the real password, only its BCrypt code
    private String encode(String password) {
        if (password.length() < 6 || password.length() > 40) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The password must have 6 to 40 characters");
        }
        return encoder.encode(password);
    }

    // The request only gives the names of the roles: we read the real ones in the database
    private Set<Role> findRoles(User user) {
        Set<Role> roles = new HashSet<>();
        for (Role role : user.getRoles()) {
            roles.add(roleRepository.findByName(role.getName())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found: " + role.getName())));
        }
        return roles;
    }
}
