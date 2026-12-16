
export interface CommandStatistics {
  get: number;
  set: number;
  del: number;
  incr: number;
  decr: number;
  expire: number;
}

export interface MonitoringInfo {
  keys: number;
  evicted_keys: number;
  used_memory_bytes: number;
  max_memory_bytes: number;
  memory_usage_percent: number;
  memory_status: "normal" | "warning" | "critical" | "unavailable";
  active_connections: number;
  commands: CommandStatistics;
}
export interface KeyInfo {
  key: string;
  type: string;
  value: unknown;
  ttl: number;
}

export interface KeysResponse {
  keys: KeyInfo[];
}