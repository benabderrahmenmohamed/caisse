package com.example.caisse.repository;

import com.example.caisse.models.ERole;
import com.example.caisse.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    // true if at least one user has this role
    boolean existsByRolesName(ERole name);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    // The same questions, but about ANOTHER user (used by update)
    boolean existsByUsernameAndIdNot(String username, Long id);

    boolean existsByEmailAndIdNot(String email, Long id);
}
