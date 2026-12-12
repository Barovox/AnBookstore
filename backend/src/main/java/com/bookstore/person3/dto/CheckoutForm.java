package com.bookstore.person3.dto;

import com.bookstore.dto.ValidationRules;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
public class CheckoutForm {
    @NotBlank(message="Please enter the recipient name") @Size(max=150, message="Recipient name must be at most 150 characters") private String recipientName;
    @NotBlank(message="Please enter the phone number") @Pattern(regexp=ValidationRules.PHONE_REGEX, message=ValidationRules.PHONE_MESSAGE) private String recipientPhone;
    @NotBlank(message="Please enter the address") @Size(max=255, message="Address must be at most 255 characters") private String shippingAddress;
    @NotBlank(message="Please enter the city or province") @Size(max=100, message="City must be at most 100 characters") private String shippingCity;
    @Size(max=20, message="Postal code must be at most 20 characters") private String shippingPostal;
    @Size(max=100, message="Country must be at most 100 characters") private String shippingCountry="Vietnam";
    @Size(max=2000, message="Note must be at most 2000 characters") private String customerNote;
    public String getRecipientName(){return recipientName;} public void setRecipientName(String v){recipientName=v;}
    public String getRecipientPhone(){return recipientPhone;} public void setRecipientPhone(String v){recipientPhone=v;}
    public String getShippingAddress(){return shippingAddress;} public void setShippingAddress(String v){shippingAddress=v;}
    public String getShippingCity(){return shippingCity;} public void setShippingCity(String v){shippingCity=v;}
    public String getShippingPostal(){return shippingPostal;} public void setShippingPostal(String v){shippingPostal=v;}
    public String getShippingCountry(){return shippingCountry;} public void setShippingCountry(String v){shippingCountry=v;}
    public String getCustomerNote(){return customerNote;} public void setCustomerNote(String v){customerNote=v;}
}
