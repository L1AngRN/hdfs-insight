package com.hdfsmanager.cluster.service;

import com.hdfsmanager.cluster.dto.YarnClusterStatusDTO;

public interface YarnStatusService {

    YarnClusterStatusDTO getYarnClusterStatus();
}
