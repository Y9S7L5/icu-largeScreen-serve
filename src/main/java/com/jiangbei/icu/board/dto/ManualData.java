package com.jiangbei.icu.board.dto;

/**
 * 手工录入 / 可持久化字段。
 *
 * <p>手术人数、备注、特殊治疗、今日重点、三个值班电话（默认取白板上的电话，修改后一直生效）、值班医生。
 */
public class ManualData {

    /** 今日手术人数（手填） */
    private int surgery;

    /** 备注 */
    private String remark = "";

    /** 特殊治疗 */
    private String specialTreatment = "";

    /** 今日重点 */
    private String focus = "";

    /** 值班医生（手动输入） */
    private String dutyDoctor = "";

    /** 住院总值班电话（默认图片中的电话） */
    private String inpatientDutyPhone = "13883320342";

    /** 护理总值班电话 */
    private String nursingDutyPhone = "17726630779";

    /** 保卫科中控室电话 */
    private String securityPhone = "67735894";

    public int getSurgery() {
        return surgery;
    }

    public void setSurgery(int surgery) {
        this.surgery = surgery;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public String getSpecialTreatment() {
        return specialTreatment;
    }

    public void setSpecialTreatment(String specialTreatment) {
        this.specialTreatment = specialTreatment;
    }

    public String getFocus() {
        return focus;
    }

    public void setFocus(String focus) {
        this.focus = focus;
    }

    public String getDutyDoctor() {
        return dutyDoctor;
    }

    public void setDutyDoctor(String dutyDoctor) {
        this.dutyDoctor = dutyDoctor;
    }

    public String getInpatientDutyPhone() {
        return inpatientDutyPhone;
    }

    public void setInpatientDutyPhone(String inpatientDutyPhone) {
        this.inpatientDutyPhone = inpatientDutyPhone;
    }

    public String getNursingDutyPhone() {
        return nursingDutyPhone;
    }

    public void setNursingDutyPhone(String nursingDutyPhone) {
        this.nursingDutyPhone = nursingDutyPhone;
    }

    public String getSecurityPhone() {
        return securityPhone;
    }

    public void setSecurityPhone(String securityPhone) {
        this.securityPhone = securityPhone;
    }
}
