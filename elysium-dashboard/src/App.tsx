
import { useEffect, useState } from "react";
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Legend,
} from "recharts";

import { fetchMonitoringInfo } from "./services/monitoringService";
import type { MonitoringInfo } from "./types/monitoring";
import KeyExplorer from "./components/KeyExplorer";
import "./App.css";

const CHART_COLORS = [
  "#8b5cf6",
  "#06b6d4",
  "#f59e0b",
  "#22c55e",
  "#ec4899",
  "#f97316",
];

function formatBytes(bytes: number) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(2)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function App() {
  const [monitoringInfo, setMonitoringInfo] =
    useState<MonitoringInfo | null>(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  useEffect(() => {
    let isMounted = true;

    async function loadMonitoringInfo() {
      try {
        const data = await fetchMonitoringInfo();

        if (!isMounted) return;

        setMonitoringInfo(data);
        setError(null);
        setLastUpdated(new Date());
      } catch (err) {
        if (!isMounted) return;

        setError(
          err instanceof Error
            ? err.message
            : "Unable to connect to Elysium"
        );
      } finally {
        if (isMounted) setLoading(false);
      }
    }

    loadMonitoringInfo();

    const intervalId = window.setInterval(
      loadMonitoringInfo,
      2000
    );

    return () => {
      isMounted = false;
      window.clearInterval(intervalId);
    };
  }, []);

  const commandData = monitoringInfo
    ? [
        { name: "GET", value: monitoringInfo.commands.get },
        { name: "SET", value: monitoringInfo.commands.set },
        { name: "DEL", value: monitoringInfo.commands.del },
        { name: "INCR", value: monitoringInfo.commands.incr },
        { name: "DECR", value: monitoringInfo.commands.decr },
        { name: "EXPIRE", value: monitoringInfo.commands.expire },
      ]
    : [];

  const activeCommandData = commandData.filter(
    (command) => command.value > 0
  );

  const totalCommands = commandData.reduce(
    (total, command) => total + command.value,
    0
  );


  const memoryPercent =
  monitoringInfo?.memory_usage_percent ?? 0;

  const memoryStatus =
    monitoringInfo?.memory_status ?? "unavailable";

  const memoryStatusLabel =
    memoryStatus === "critical"
      ? "Critical usage"
      : memoryStatus === "warning"
        ? "High usage"
        : memoryStatus === "normal"
          ? "Normal usage"
          : "Unavailable";
  const connectionStatus = loading
    ? "Connecting..."
    : error
      ? monitoringInfo
        ? "Connection unstable"
        : "Disconnected"
      : "Connected";

  return (
    <main className="dashboard">
      {/* Dashboard Header */}
      <header className="dashboard-header">
        <div>
          <h1>Elysium</h1>
          <p>In-memory database monitoring</p>
        </div>

        <div
          className={`connection-status ${
            error ? "offline" : "online"
          }`}
        >
          <span className="status-dot" />
          {connectionStatus}
        </div>
      </header>

      {/* Main Metrics */}
      <section className="metrics-grid">
        <article className="metric-card">
          <p>Total Keys</p>
          <h2>{monitoringInfo?.keys ?? "--"}</h2>
        </article>
        <article className="metric-card">
          <p>Evicted Keys</p>
          <h2>{monitoringInfo?.evicted_keys ?? "--"}</h2>
        </article>
        <article className="metric-card">
          <p>Memory Usage</p>
          <h2>
            {monitoringInfo
              ? formatBytes(monitoringInfo.used_memory_bytes)
              : "--"}
          </h2>
        </article>

        <article className="metric-card">
          <p>Active Connections</p>
          <h2>
            {monitoringInfo?.active_connections ?? "--"}
          </h2>
        </article>
      </section>

      {/* Memory Utilization */}
      <section className="memory-card">
        <div className="memory-header">
          <div>
            <h2>Memory Utilization</h2>
            <p>Estimated storage usage against configured capacity</p>
          </div>

          <span className={`memory-status ${memoryStatus}`}>
            {monitoringInfo ? memoryStatusLabel : "Unavailable"}
          </span>
        </div>

        <div className="memory-values">
          <div>
            <span className="memory-percent">
              {monitoringInfo
                ? `${memoryPercent.toFixed(2)}%`
                : "--"}
            </span>
            <span className="memory-caption">Used</span>
          </div>

          <div className="memory-limit">
            <span>Capacity</span>
            <strong>
              {monitoringInfo
                ? formatBytes(monitoringInfo.max_memory_bytes)
                : "--"}
            </strong>
          </div>
        </div>

        <div
          className="memory-progress-track"
          role="progressbar"
          aria-label="Memory utilization"
          aria-valuenow={monitoringInfo ? memoryPercent : 0}
          aria-valuemin={0}
          aria-valuemax={100}
        >
          <div
            className={`memory-progress-fill ${memoryStatus}`}
            style={{
              width: `${Math.min(Math.max(memoryPercent, 0), 100)}%`,
            }}
          />
        </div>

        <div className="memory-footer">
          <span>
            Used:{" "}
            {monitoringInfo
              ? formatBytes(monitoringInfo.used_memory_bytes)
              : "--"}
          </span>

          <span>
            Limit:{" "}
            {monitoringInfo
              ? formatBytes(monitoringInfo.max_memory_bytes)
              : "--"}
          </span>
        </div>

        <p className="memory-note">
          Memory limits are enforced. Least-recently-used keys may be evicted
          when additional capacity is required; writes are rejected if sufficient
          capacity cannot be reclaimed.
        </p>
      </section>

      {/* Command Statistics */}
      <section className="charts-grid">
        <article className="chart-card">
          <h2>Command Execution</h2>
          <p>Execution count by command</p>

          <div className="chart-container">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={commandData}>
                <CartesianGrid
                  strokeDasharray="3 3"
                  stroke="#27272a"
                />
                <XAxis dataKey="name" stroke="#a1a1aa" />
                <YAxis
                  allowDecimals={false}
                  stroke="#a1a1aa"
                />
                <Tooltip
                  contentStyle={{
                    background: "#18181b",
                    border: "1px solid #3f3f46",
                    borderRadius: "8px",
                    color: "#fff",
                  }}
                />
                <Bar
                  dataKey="value"
                  name="Executions"
                  fill="#8b5cf6"
                  radius={[5, 5, 0, 0]}
                />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </article>

        <article className="chart-card">
          <h2>Command Distribution</h2>
          <p>Share of total command activity</p>

          <div className="chart-container">
            {totalCommands === 0 ? (
              <div className="empty-chart">
                No command activity yet
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={activeCommandData}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    innerRadius={65}
                    outerRadius={100}
                    paddingAngle={4}
                  >
                    {activeCommandData.map((command) => (
                      <Cell
                        key={command.name}
                        fill={
                          CHART_COLORS[
                            commandData.findIndex(
                              (item) => item.name === command.name
                            )
                          ]
                        }
                      />
                    ))}
                  </Pie>

                  <Tooltip
                    contentStyle={{
                      background: "#18181b",
                      border: "1px solid #3f3f46",
                      borderRadius: "8px",
                      color: "#fff",
                    }}
                  />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>
        </article>
      </section>

      {/* Key Explorer */}
      <KeyExplorer />

      {/* Status Messages */}
      {loading && (
        <p className="message">
          Loading monitoring data...
        </p>
      )}

      {error && (
        <p className="error-message">
          {monitoringInfo
            ? "Unable to refresh metrics. Showing the last successful data."
            : error}
        </p>
      )}

      {lastUpdated && (
        <p className="message">
          Last updated: {lastUpdated.toLocaleTimeString()}
          {" · "}Auto-refresh: 2 seconds
        </p>
      )}
    </main>
  );
}

export default App;
