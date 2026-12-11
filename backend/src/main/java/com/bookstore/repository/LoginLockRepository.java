package com.bookstore.repository;

import com.bookstore.entity.LoginLock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginLockRepository extends JpaRepository<LoginLock, String> {
}
