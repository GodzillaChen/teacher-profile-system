// @author skye17
// 操作名称解析：把 HTTP 方法与接口路径翻译成管理端可读的中文操作名称
// 例如 POST /api/teachers -> 新增教师，PUT /api/achievements/3/audit -> 审核教科研成果
package cn.skye17.teacherphoto.support;

public final class OperationActionResolver {

    private OperationActionResolver() {
    }

    public static String resolve(String method, String uri) {
        if (uri == null) {
            return method;
        }
        if (uri.equals("/api/auth/login")) {
            return "登录系统";
        }
        if (uri.equals("/api/auth/logout")) {
            return "退出登录";
        }
        if (uri.startsWith("/api/operation-logs")) {
            return "查看操作日志";
        }

        if (uri.startsWith("/api/teachers/emp-no/")) {
            return "查看教师档案";
        }
        if (uri.startsWith("/api/teachers")) {
            return switch (method) {
                case "POST" -> "新增教师";
                case "PUT" -> "修改教师";
                case "DELETE" -> "删除教师";
                default -> "查询教师列表";
            };
        }

        if (uri.startsWith("/api/users")) {
            if (uri.endsWith("/role")) {
                return "修改账号角色";
            }
            if (uri.endsWith("/status")) {
                return "启用或停用账号";
            }
            return "POST".equals(method) ? "新增账号" : "查询账号列表";
        }

        if (uri.startsWith("/api/depts")) {
            if (uri.contains("/manager")) {
                return "设置部门管理员";
            }
            return switch (method) {
                case "POST" -> "新增部门";
                case "PUT" -> "修改部门名称";
                case "DELETE" -> "删除部门";
                default -> "查询部门列表";
            };
        }

        if (uri.startsWith("/api/achievements")) {
            if (uri.contains("/audit")) {
                return "人事审核教科研成果";
            }
            if (uri.contains("/download")) {
                return "下载成果附件";
            }
            if ("POST".equals(method) && uri.contains("/files")) {
                return "上传成果附件";
            }
            if ("DELETE".equals(method) && uri.contains("/files")) {
                return "删除成果附件";
            }
            if ("POST".equals(method)) {
                return "填报教科研成果";
            }
            if ("PUT".equals(method)) {
                return "修改教科研成果";
            }
            if ("DELETE".equals(method)) {
                return "删除教科研成果";
            }
            if (uri.startsWith("/api/achievements/emp-no/")) {
                return "查看教师成果";
            }
            return "查询教科研成果";
        }

        if (uri.startsWith("/api/edu-records")) {
            if (uri.contains("/audit")) {
                return "人事审核继续教育记录";
            }
            if (uri.contains("/download")) {
                return "下载继续教育附件";
            }
            if ("POST".equals(method) && uri.contains("/files")) {
                return "上传继续教育附件";
            }
            if ("DELETE".equals(method) && uri.contains("/files")) {
                return "删除继续教育附件";
            }
            if ("POST".equals(method)) {
                return "上报继续教育记录";
            }
            if ("PUT".equals(method)) {
                return "修改继续教育记录";
            }
            if ("DELETE".equals(method)) {
                return "删除继续教育记录";
            }
            if (uri.startsWith("/api/edu-records/emp-no/")) {
                return "查看教师继续教育";
            }
            return "查询继续教育记录";
        }

        if (uri.startsWith("/api/plan-tasks")) {
            return switch (method) {
                case "POST" -> "新增计划任务";
                case "PUT" -> "修改计划任务";
                case "DELETE" -> "删除计划任务";
                default -> "查询计划任务";
            };
        }

        if (uri.startsWith("/api/monthly-hours/import")) {
            return "导入月度课时";
        }
        if (uri.startsWith("/api/monthly-hours/template")) {
            return "下载课时导入模板";
        }
        if (uri.startsWith("/api/monthly-hours")) {
            return "查询月度课时";
        }
        if (uri.startsWith("/api/scores")) {
            return "查询五维评分";
        }
        if (uri.startsWith("/api/trainings")) {
            return "查询培训画像";
        }
        if (uri.startsWith("/api/growth")) {
            return "查询成长分析";
        }
        if (uri.startsWith("/api/dept/stats")) {
            return "查询部门统计";
        }
        if (uri.startsWith("/api/dimensions")) {
            return "查询评价维度";
        }
        if (uri.startsWith("/api/ai")) {
            return "AI 智能点评";
        }
        return method + " " + uri;
    }
}
