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

  const memoryPercent = monitoringInfo?.memory_usage_percent ?? 0;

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
      <div className="dashboard-container">
        {/* Dashboard Header */}
        <header className="dashboard-header">
          <div className="brand-group">
            <div className="brand-title-row">
              <h1>Elysium</h1>
              <span className="version-badge">v1.0.0</span>
            </div>
            <p>Real-time in-memory database monitoring</p>
          </div>

          <div className="header-actions">
            {lastUpdated && (
              <span className="last-updated-pill">
                Updated {lastUpdated.toLocaleTimeString()} · 2s poll
              </span>
            )}
            <div
              className={`connection-status ${
                error ? "offline" : "online"
              }`}
            >
              <span className="status-dot" />
              {connectionStatus}
            </div>
          </div>
        </header>

        {/* Inline Error Banner */}
        {error && (
          <div className="error-banner" role="alert">
            {monitoringInfo
              ? "Unable to refresh metrics. Showing the last successful snapshot."
              : error}
          </div>
        )}

        {/* Main Metrics */}
        <section className="metrics-grid">
          <article className="metric-card accent-violet">
            <div className="metric-top">
              <p>Total Keys</p>
              <span className="metric-tag">STORE</span>
            </div>
            <h2>{monitoringInfo?.keys ?? "--"}</h2>
          </article>

          <article className="metric-card accent-amber">
            <div className="metric-top">
              <p>Evicted Keys</p>
              <span className="metric-tag">LRU</span>
            </div>
            <h2>{monitoringInfo?.evicted_keys ?? "--"}</h2>
          </article>

          <article className="metric-card accent-cyan">
            <div className="metric-top">
              <p>Memory Usage</p>
              <span className="metric-tag">HEAP</span>
            </div>
            <h2>
              {monitoringInfo
                ? formatBytes(monitoringInfo.used_memory_bytes)
                : "--"}
            </h2>
          </article>

          <article className="metric-card accent-emerald">
            <div className="metric-top">
              <p>Active Connections</p>
              <span className="metric-tag">TCP</span>
            </div>
            <h2>{monitoringInfo?.active_connections ?? "--"}</h2>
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
              <span className="status-dot-sm" />
              {monitoringInfo ? memoryStatusLabel : "Unavailable"}
            </span>
          </div>

          <div className="memory-values">
            <div className="memory-percent-group">
              <span className="memory-percent">
                {monitoringInfo
                  ? `${memoryPercent.toFixed(2)}%`
                  : "--"}
              </span>
              <span className="memory-caption">Used</span>
            </div>

            <div className="memory-limit">
              <span>Configured Capacity</span>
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
              <strong>
                {monitoringInfo
                  ? formatBytes(monitoringInfo.used_memory_bytes)
                  : "--"}
              </strong>
            </span>

            <span>
              Limit:{" "}
              <strong>
                {monitoringInfo
                  ? formatBytes(monitoringInfo.max_memory_bytes)
                  : "--"}
              </strong>
            </span>
          </div>

          <p className="memory-note">
            Memory limits are enforced. Least-recently-used keys may be evicted
            when additional capacity is required; writes are rejected if
            sufficient capacity cannot be reclaimed.
          </p>
        </section>

        {/* Command Statistics */}
        <section className="charts-grid">
          <article className="chart-card">
            <div className="chart-header">
              <div>
                <h2>Command Execution</h2>
                <p>Execution count by command</p>
              </div>
              <span className="chart-badge">
                {totalCommands.toLocaleString()} total
              </span>
            </div>

            <div className="chart-container">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={commandData} barCategoryGap="24%">
                  <defs>
                    <linearGradient
                      id="barGradient"
                      x1="0"
                      y1="0"
                      x2="0"
                      y2="1"
                    >
                      <stop offset="0%" stopColor="#a78bfa" stopOpacity={1} />
                      <stop
                        offset="100%"
                        stopColor="#6d28d9"
                        stopOpacity={0.75}
                      />
                    </linearGradient>
                  </defs>
                  <CartesianGrid
                    strokeDasharray="3 3"
                    vertical={false}
                    stroke="rgba(255,255,255,0.06)"
                  />
                  <XAxis
                    dataKey="name"
                    stroke="#71717a"
                    tick={{ fill: "#a1a1aa", fontSize: 12 }}
                    axisLine={false}
                    tickLine={false}
                  />
                  <YAxis
                    allowDecimals={false}
                    stroke="#71717a"
                    tick={{ fill: "#a1a1aa", fontSize: 12 }}
                    axisLine={false}
                    tickLine={false}
                  />
                  <Tooltip
                    cursor={{ fill: "rgba(139, 92, 246, 0.08)" }}
                    contentStyle={{
                      background: "rgba(18, 18, 22, 0.95)",
                      border: "1px solid rgba(255,255,255,0.12)",
                      borderRadius: "10px",
                      color: "#f4f4f5",
                      boxShadow: "0 10px 30px rgba(0,0,0,0.4)",
                    }}
                  />
                  <Bar
                    dataKey="value"
                    name="Executions"
                    fill="url(#barGradient)"
                    radius={[6, 6, 0, 0]}
                  />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </article>

          <article className="chart-card">
            <div className="chart-header">
              <div>
                <h2>Command Distribution</h2>
                <p>Share of total command activity</p>
              </div>
              <span className="chart-badge">
                {activeCommandData.length} active
              </span>
            </div>

            <div className="chart-container pie-wrapper">
              {totalCommands === 0 ? (
                <div className="empty-chart">
                  No command activity yet
                </div>
              ) : (
                <>
                  <div className="pie-center-label">
                    <strong>{totalCommands}</strong>
                    <span>cmds</span>
                  </div>
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie
                        data={activeCommandData}
                        dataKey="value"
                        nameKey="name"
                        cx="50%"
                        cy="48%"
                        innerRadius={68}
                        outerRadius={102}
                        paddingAngle={4}
                        stroke="rgba(9,9,11,0.8)"
                        strokeWidth={2}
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
                          background: "rgba(18, 18, 22, 0.95)",
                          border: "1px solid rgba(255,255,255,0.12)",
                          borderRadius: "10px",
                          color: "#f4f4f5",
                          boxShadow: "0 10px 30px rgba(0,0,0,0.4)",
                        }}
                      />
                      <Legend
                        iconType="circle"
                        wrapperStyle={{ fontSize: "12px", color: "#a1a1aa" }}
                      />
                    </PieChart>
                  </ResponsiveContainer>
                </>
              )}
            </div>
          </article>
        </section>

        {/* Key Explorer */}
        <KeyExplorer />

        {/* Footer Status */}
        <footer className="dashboard-footer">
          {loading && <span>Loading monitoring data...</span>}
          {!loading && lastUpdated && (
            <span>
              Elysium Monitor · Last synced {lastUpdated.toLocaleTimeString()} ·
              Auto-refresh every 2s
            </span>
          )}
        </footer>
      </div>
    </main>
  );
}

export default App;