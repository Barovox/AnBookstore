package com.bookstore.dto;

import com.bookstore.entity.Account;
import com.bookstore.entity.Customer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Email and role cannot be changed here. Date of birth is for customers only. */
public class ProfileForm {

    @NotBlank(message = "Vui lòng nhập họ")
    @Size(max = 100, message = "Họ tối đa 100 ký tự")
    private String lastName;

    @NotBlank(message = "Vui lòng nhập tên")
    @Size(max = 100, message = "Tên tối đa 100 ký tự")
    private String firstName;

    @Pattern(regexp = ValidationRules.PHONE_REGEX, message = ValidationRules.PHONE_MESSAGE)
    private String phone;

    @Past(message = "Ngày sinh phải trước hôm nay")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    public static ProfileForm from(Account account) {
        ProfileForm form = new ProfileForm();
        form.setLastName(account.getLastName());
        form.setFirstName(account.getFirstName());
        form.setPhone(account.getPhone());
        if (account instanceof Customer customer) {
            form.setDateOfBirth(customer.getDateOfBirth());
        }
        return form;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }
}
