package com.hdfsmanager.cluster.service;

import com.hdfsmanager.cluster.dto.HdfsClusterStatusDTO;

public interface ClusterStatusService {

    HdfsClusterStatusDTO getHdfsClusterStatus();
}
