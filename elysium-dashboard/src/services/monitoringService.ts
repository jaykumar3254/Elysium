
import type { MonitoringInfo } from "../types/monitoring";
import type { KeysResponse } from "../types/monitoring";

const API_BASE_URL =
  import.meta.env.VITE_MONITOR_API_URL || "http://localhost:8080";

export async function fetchMonitoringInfo(): Promise<MonitoringInfo> {
  const response = await fetch(`${API_BASE_URL}/monitor/info`);

  if (!response.ok) {
    throw new Error(
      `Monitoring API error: ${response.status} ${response.statusText}`
    );
  }

  return (await response.json()) as MonitoringInfo;
}
export async function fetchKeys(): Promise<KeysResponse> {
  const response = await fetch(`${API_BASE_URL}/monitor/keys`);

  if (!response.ok) {
    throw new Error(
      `Keys API error: ${response.status} ${response.statusText}`
    );
  }

  return (await response.json()) as KeysResponse;
}
