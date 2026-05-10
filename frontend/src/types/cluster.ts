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

export interface HdfsClusterStatus {
  defaultFs: string
  user: string
  nameNodeUri: string
  storage: StorageSummary
  liveDataNodeCount: number
  deadDataNodeCount: number
  dataNodes: DataNodeInfo[]
  collectedAt: string
}
