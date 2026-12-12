"use strict";

const list = document.querySelector("#assessment-list");
const form = document.querySelector("#gpa-form");
const addButton = document.querySelector("#add-assessment");
const errorBox = document.querySelector("#gpa-error");
const calculateButton = document.querySelector("#calculate-button");
let csrfToken = "";

const defaults = [
    { name: "Quiz 1", category: "QUIZ", weight: "10", score: "85" },
    { name: "Assignment 1", category: "ASSIGNMENT", weight: "20", score: "88" },
    { name: "Project 1", category: "PROJECT", weight: "20", score: "" }
];

function addAssessment(data = {}) {
    if (list.children.length >= 100) return;
    const row = document.createElement("div");
    row.className = "assessment-row";
    row.innerHTML = `
        <input class="assessment-name" type="text" maxlength="80" aria-label="Assessment name / 项目名称" placeholder="Item name / 项目名称" required>
        <select class="assessment-category" aria-label="Category / 类别">
            <option value="QUIZ">Quiz / 测验</option>
            <option value="ASSIGNMENT">Assignment / 作业</option>
            <option value="PROJECT">Project / 项目</option>
            <option value="TEST">Test / 单元测试</option>
            <option value="FINAL_EXAM">Final Exam / 期末考试</option>
        </select>
        <input class="assessment-weight" type="number" min="0.01" max="100" step="0.01" aria-label="Weight percent / 权重百分比" placeholder="Weight" required>
        <input class="assessment-score" type="number" min="0" max="100" step="0.01" aria-label="Score percent; blank if upcoming / 分数，未考留空" placeholder="Upcoming">
        <button class="remove-assessment" type="button" aria-label="Remove assessment / 删除项目" title="Remove / 删除">×</button>`;
    row.querySelector(".assessment-name").value = data.name || `Quiz ${document.querySelectorAll('.assessment-category option[value="QUIZ"]:checked').length + 1}`;
    row.querySelector(".assessment-category").value = data.category || "QUIZ";
    row.querySelector(".assessment-weight").value = data.weight ?? "";
    row.querySelector(".assessment-score").value = data.score ?? "";
    row.querySelector(".remove-assessment").addEventListener("click", () => {
        if (list.children.length === 1) {
            showError("Keep at least one assessment. / 至少保留一个考核项目。");
            return;
        }
        row.remove();
        updateWeightStatus();
        updateRemoveButtons();
    });
    row.addEventListener("input", () => {
        errorBox.textContent = "";
        updateWeightStatus();
    });
    row.addEventListener("change", updateWeightStatus);
    list.append(row);
    updateWeightStatus();
    updateRemoveButtons();
}

function updateRemoveButtons() {
    addButton.disabled = list.children.length >= 100;
}

function readNumber(input, label, allowBlank, allowZero) {
    const raw = input.value.trim();
    if (!raw) {
        if (allowBlank) return null;
        throw new Error(`${label} is required / 请填写${label}。`);
    }
    if (!/^\d+(\.\d{1,2})?$/.test(raw)) {
        throw new Error(`${label} must be a number with at most 2 decimals / ${label}须为最多两位小数的数字。`);
    }
    const value = Number(raw);
    const minimumValid = allowZero ? value >= 0 : value > 0;
    if (!Number.isFinite(value) || !minimumValid || value > 100) {
        throw new Error(`${label} must be ${allowZero ? "0–100" : "greater than 0 and at most 100"} / ${label}超出范围。`);
    }
    return value;
}

function collectRequest() {
    const subject = document.querySelector("#subject").value.trim();
    if (!subject) throw new Error("Enter a subject name. / 请填写课程名称。");
    const targetInput = document.querySelector("#target");
    const target = readNumber(targetInput, "Target / 目标成绩", false, true);
    const names = new Set();
    let finalExams = 0;
    let total = 0;
    const assessments = [...list.children].map((row, index) => {
        const name = row.querySelector(".assessment-name").value.trim();
        if (!name) throw new Error(`Assessment ${index + 1}: enter a name / 请填写第 ${index + 1} 项名称。`);
        const normalized = name.toLocaleLowerCase();
        if (names.has(normalized)) throw new Error(`Duplicate assessment name: ${name} / 项目名称不能重复。`);
        names.add(normalized);
        const category = row.querySelector(".assessment-category").value;
        if (category === "FINAL_EXAM" && ++finalExams > 1) {
            throw new Error("Only one Final Exam is allowed. / Final Exam 只能添加一次。");
        }
        const weight = readNumber(row.querySelector(".assessment-weight"), `Weight for ${name} / ${name} 的权重`, false, false);
        const score = readNumber(row.querySelector(".assessment-score"), `Score for ${name} / ${name} 的分数`, true, true);
        total += weight;
        return { name, category, weight, score };
    });
    if (total > 100.000001) {
        throw new Error(`Total weight is ${Number(total.toFixed(2))}%; it cannot exceed 100%. / 当前权重合计 ${Number(total.toFixed(2))}%，不能超过 100%。`);
    }
    if (!assessments.some(item => item.score !== null)) {
        throw new Error("Enter at least one completed score. / 请至少填写一个已完成分数。");
    }
    return { subject, target, assessments };
}

function updateWeightStatus() {
    let total = 0;
    list.querySelectorAll(".assessment-weight").forEach(input => {
        const value = Number(input.value);
        if (input.value && Number.isFinite(value)) total += value;
    });
    total = Number(total.toFixed(2));
    const valid = total <= 100.000001;
    const badge = document.querySelector("#weight-status");
    const unassigned = Math.max(0, Number((100 - total).toFixed(2)));
    badge.textContent = `${total}% planned · ${unassigned}% unassigned`;
    badge.classList.toggle("valid", valid);
}

function showError(message) {
    errorBox.textContent = message;
}

async function ensureSession() {
    if (csrfToken) return;
    const response = await fetch("/api/auth/session", { headers: { Accept: "application/json" }, credentials: "same-origin" });
    const body = await response.json();
    if (!response.ok || !body.success || !body.data.csrfToken) throw new Error("Unable to start a secure session / 无法建立安全会话");
    csrfToken = body.data.csrfToken;
}

async function calculate(request) {
    await ensureSession();
    const response = await fetch("/api/gpa/calculate", {
        method: "POST",
        headers: { Accept: "application/json", "Content-Type": "application/json", "X-CSRF-Token": csrfToken },
        credentials: "same-origin",
        body: JSON.stringify(request)
    });
    const body = await response.json().catch(() => null);
    if (!response.ok || !body?.success) throw new Error(body?.message || "Calculation failed / 计算失败，请稍后重试");
    return body.data;
}

function renderResult(result) {
    document.querySelector("#current-grade").textContent = result.currentGrade;
    document.querySelector("#grade-level").textContent = `Level ${result.level}`;
    document.querySelector("#result-subject").textContent = `${result.subject} · Target ${result.target}%`;
    document.querySelector("#completed-weight").textContent = result.completedWeight;
    document.querySelector("#remaining-weight").textContent = result.remainingWeight;
    document.querySelector("#planned-weight").textContent = result.plannedWeight;
    document.querySelector("#unassigned-weight").textContent = result.unassignedWeight;
    document.querySelector("#weight-progress-bar").style.width = `${result.completedWeight}%`;
    document.querySelector("#required-grade").textContent = result.requiredRemainingAverage ?? "—";
    document.querySelector("#maximum-grade").textContent = result.maximumPossible;
    document.querySelector("#completed-count").textContent = `${result.completedCount} / ${result.assessmentCount}`;
    document.querySelector("#target-message").textContent = result.targetMessage;
    const headings = {
        ON_TRACK: "Your target is within reach.",
        ALREADY_REACHED: "Target secured.",
        NOT_POSSIBLE: "Target needs a rethink."
    };
    document.querySelector("#target-heading").textContent = headings[result.targetStatus] || "Target forecast";
    const requiredLabels = {
        ON_TRACK: "Average needed across all remaining course weight / 全部剩余课程所需加权平均分",
        ALREADY_REACHED: "Target secured / 即使剩余项目得 0 分也能达标",
        NOT_POSSIBLE: "No achievable remaining average / 无可达成的剩余平均分"
    };
    document.querySelector("#required-label").textContent = requiredLabels[result.targetStatus] || "Target forecast";
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    errorBox.textContent = "";
    let request;
    try {
        request = collectRequest();
    } catch (error) {
        showError(error.message);
        return;
    }
    calculateButton.disabled = true;
    calculateButton.querySelector("span").firstChild.textContent = "Calculating… ";
    try {
        renderResult(await calculate(request));
    } catch (error) {
        showError(error.message);
    } finally {
        calculateButton.disabled = false;
        calculateButton.querySelector("span").firstChild.textContent = "Calculate my grade ";
    }
});

addButton.addEventListener("click", () => addAssessment());
defaults.forEach(addAssessment);
