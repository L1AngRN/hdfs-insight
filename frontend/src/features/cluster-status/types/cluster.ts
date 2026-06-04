export interface StorageSummary {
  capacityBytes: number
  usedBytes: number
  remainingBytes: number
  usedPercent: number
}

export interface DataNodeInfo {
  name: string
  hostName: string
  networkLocation: string
  status: 'LIVE' | 'DEAD' | 'DECOMMISSIONED' | 'UNKNOWN' | string
  capacityBytes: number
  dfsUsedBytes: number
  nonDfsUsedBytes: number
  remainingBytes: number
  usedPercent: number
  xceiverCount: number
  lastUpdate: string
}

export interface NameNodeMetadata {
  fileCount: number
  directoryCount: number
  blockCount: number
  metadataObjectCount: number
  defaultReplication: number
  defaultBlockSizeBytes: number
}

export interface HdfsClusterStatus {
  defaultFs: string
  user: string
  nameNodeUri: string
  storage: StorageSummary
  nameNodeMetadata: NameNodeMetadata
  liveDataNodeCount: number
  deadDataNodeCount: number
  dataNodes: DataNodeInfo[]
  collectedAt: string
}

export interface YarnNodeInfo {
  id: string
  hostName: string
  httpAddress: string
  state: string
  rack: string
  usedMemoryMb: number
  availableMemoryMb: number
  containerCount: number
  healthReport: string
  lastHealthUpdate: string | null
}

export interface YarnClusterStatus {
  resourceManagerUrl: string
  totalNodeManagerCount: number
  runningNodeManagerCount: number
  unhealthyNodeManagerCount: number
  nodes: YarnNodeInfo[]
  collectedAt: string
}
