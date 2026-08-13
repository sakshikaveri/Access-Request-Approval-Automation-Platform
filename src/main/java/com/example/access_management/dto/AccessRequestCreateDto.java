package com.example.access_management.dto;

import com.example.access_management.entity.AccessRequest;

public class AccessRequestCreateDto {
    private AccessRequest.ResourceType resourceType;
    private String resourceName;
    private String justification;

    public AccessRequest.ResourceType getResourceType() { return resourceType; }
    public void setResourceType(AccessRequest.ResourceType resourceType) { this.resourceType = resourceType; }

    public String getResourceName() { return resourceName; }
    public void setResourceName(String resourceName) { this.resourceName = resourceName; }

    public String getJustification() { return justification; }
    public void setJustification(String justification) { this.justification = justification; }
}
