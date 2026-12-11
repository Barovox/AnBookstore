package com.bookstore.person3.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public class CheckoutForm {
    @NotBlank @Size(max=150) private String recipientName;
    @NotBlank @Size(max=30) private String recipientPhone;
    @NotBlank @Size(max=255) private String shippingAddress;
    @NotBlank @Size(max=100) private String shippingCity;
    @Size(max=20) private String shippingPostal;
    @Size(max=100) private String shippingCountry="Vietnam";
    @Size(max=2000) private String customerNote;
    public String getRecipientName(){return recipientName;} public void setRecipientName(String v){recipientName=v;}
    public String getRecipientPhone(){return recipientPhone;} public void setRecipientPhone(String v){recipientPhone=v;}
    public String getShippingAddress(){return shippingAddress;} public void setShippingAddress(String v){shippingAddress=v;}
    public String getShippingCity(){return shippingCity;} public void setShippingCity(String v){shippingCity=v;}
    public String getShippingPostal(){return shippingPostal;} public void setShippingPostal(String v){shippingPostal=v;}
    public String getShippingCountry(){return shippingCountry;} public void setShippingCountry(String v){shippingCountry=v;}
    public String getCustomerNote(){return customerNote;} public void setCustomerNote(String v){customerNote=v;}
}
