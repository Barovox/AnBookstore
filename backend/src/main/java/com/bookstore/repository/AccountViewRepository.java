package com.bookstore.repository;

import com.bookstore.entity.AccountView;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/** Read-only: account_view is a database view. */
public interface AccountViewRepository extends Repository<AccountView, String>, JpaSpecificationExecutor<AccountView> {
}
