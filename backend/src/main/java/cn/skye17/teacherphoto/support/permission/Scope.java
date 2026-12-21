// @author skye17
// 权限范围：同一个权限点在不同角色上的"能管多宽"，不进权限码，避免三段码组合爆炸
package cn.skye17.teacherphoto.support.permission;

public enum Scope {

    /** 全校（admin / hr） */
    ALL,

    /** 本部门（dept） */
    DEPT,

    /** 仅本人（teacher） */
    SELF,

    /** 无权限 */
    NONE

}
